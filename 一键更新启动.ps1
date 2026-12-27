#requires -version 5
# ============================================================
#  智慧图书借阅系统 · 一键更新并启动
#  作用：拉取同伴最新代码 -> 全量编译 -> 重新部署 -> 启动 Tomcat -> 打开浏览器
# ============================================================
$ErrorActionPreference = 'Continue'
$ProgressPreference = 'SilentlyContinue'

$Repo       = $PSScriptRoot
$TomcatHome = if ($env:CATALINA_HOME) { $env:CATALINA_HOME } else { 'C:\tomcat\tomcat9' }
$JavaHome   = $null   # 由 Find-Jdk8 自动探测
$Port       = 8080
$ContextPath= '/smart-library'
$BuildRoot  = 'C:\slbuild'          # 纯英文临时目录，避免中文路径导致 javac 参数解析失败
$LogFile    = Join-Path $env:TEMP 'smart-library-startup.log'

function Find-Jdk8 {
    <#
      自动查找 JDK 8：先看 JAVA_HOME，再扫常见目录，
      用 release 文件里的 JAVA_VERSION="1.8" 确认版本，避免误选 JDK 11/17/21。
    #>
    $cands = @()
    if ($env:JAVA_HOME) { $cands += $env:JAVA_HOME }
    $cands += @(
        (Join-Path $env:USERPROFILE 'jdk\jdk8u504-b01'),
        'C:\Program Files\Java\jdk1.8.0_212',
        'C:\Program Files\Java\jdk1.8.0_202',
        'C:\Program Files\Java\jdk1.8.0_181',
        'C:\Program Files\Java\jdk1.8.0_151',
        'C:\Program Files\Java\jdk-8',
        'C:\Program Files\Eclipse Adoptium\jdk-8',
        'C:\jdk1.8', 'D:\jdk1.8'
    )
    $roots = @(
        (Join-Path $env:USERPROFILE 'jdk'),
        'C:\Program Files\Java',
        'C:\Program Files\Eclipse Adoptium',
        'D:\', 'C:\'
    )
    foreach ($root in $roots) {
        if (-not (Test-Path $root)) { continue }
        Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -match '^(jdk)?1\.?8|^jdk8u|^jdk-8' } |
            ForEach-Object { $cands += $_.FullName }
    }
    foreach ($c in ($cands | Select-Object -Unique)) {
        if (-not $c) { continue }
        if (-not (Test-Path (Join-Path $c 'bin\javac.exe'))) { continue }
        $rel = Join-Path $c 'release'
        if (Test-Path $rel) {
            if ((Get-Content $rel -Raw) -match 'JAVA_VERSION="1\.8') { return $c }
        }
        else { return $c }
    }
    return $null
}

function Write-Step($msg) { Write-Host ""; Write-Host "==> $msg" -ForegroundColor Cyan }
function Write-Ok($msg)   { Write-Host "    [OK] $msg" -ForegroundColor Green }
function Write-Warn2($msg){ Write-Host "    [!]  $msg" -ForegroundColor Yellow }
function Write-Err2($msg) { Write-Host "    [X]  $msg" -ForegroundColor Red }

# ---------- 0. 自检 ----------
Write-Step "检查运行环境"
$JavaHome = Find-Jdk8
if (-not $JavaHome) { Write-Err2 "找不到 JDK 8，请安装后重试"; Read-Host "按回车退出"; exit 1 }
if (-not (Test-Path (Join-Path $TomcatHome 'bin\catalina.bat'))) { Write-Err2 "找不到 Tomcat：$TomcatHome"; Read-Host "按回车退出"; exit 1 }
Write-Ok "JDK  $(Split-Path $JavaHome -Leaf)"
Write-Ok "Tomcat 9 已就位"
Set-Location $Repo

# ---------- 1. 释放 8080 端口 ----------
Write-Step "释放 $Port 端口"
$owners = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
          Select-Object -ExpandProperty OwningProcess -Unique
if ($owners) {
    foreach ($procId in $owners) {
        $p = Get-Process -Id $procId -ErrorAction SilentlyContinue
        if ($p) {
            Write-Warn2 "端口被 $($p.ProcessName) (PID $procId) 占用，正在停止"
            Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
        }
    }
    Start-Sleep -Seconds 2
}
# 双保险：走正常 shutdown 清掉可能残留的实例
if (Test-Path (Join-Path $TomcatHome 'bin\shutdown.bat')) {
    & (Join-Path $TomcatHome 'bin\shutdown.bat') 2>$null | Out-Null
    Start-Sleep -Seconds 2
}
$still = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
if ($still) { Write-Err2 "端口仍被占用，请手动结束占用进程后重试"; Read-Host "按回车退出"; exit 1 }
Write-Ok "端口已空闲"

# ---------- 2. 拉取最新代码 ----------
Write-Step "拉取同伴最新代码"
$ErrorActionPreference = 'SilentlyContinue'
$pull = & git pull --rebase --autostash origin master 2>&1
$ErrorActionPreference = 'Continue'
$pullText = ($pull | Out-String)
if ($LASTEXITCODE -ne 0) {
    Write-Warn2 "git pull 未成功，将使用当前本地代码继续"
    Write-Host $pullText -ForegroundColor DarkGray
    & git rebase --abort 2>$null | Out-Null
} else {
    $changed = ($pullText -notmatch 'Already up to date')
    if ($changed) { Write-Ok "已更新到最新代码" } else { Write-Ok "已是最新，无需更新" }
    Write-Host ($pullText.Trim() -split "`n" | Select-Object -First 6) -ForegroundColor DarkGray
}

# ---------- 3. 全量编译 ----------
Write-Step "编译五个模块（JDK 8）"
if (Test-Path $BuildRoot) { Remove-Item $BuildRoot -Recurse -Force }
New-Item -ItemType Directory -Path "$BuildRoot\src", "$BuildRoot\out" -Force | Out-Null

$modules = @(
    '胡子墨：数据层 + 公共底座',
    '冯四超：读者端账号与检索',
    '卢俊翔：借阅核心业务',
    '徐翊晋：信用与罚金',
    '黄子健：管理端全量'
)
$idx = 0
foreach ($m in $modules) {
    $srcDir = Join-Path $Repo "$m\src\main\java"
    if (-not (Test-Path $srcDir)) { Write-Warn2 "跳过（无源码）：$m"; continue }
    $idx++
    Copy-Item $srcDir "$BuildRoot\src\m$idx" -Recurse -Force
}
if ($idx -eq 0) { Write-Err2 "没有找到任何源码"; Read-Host "按回车退出"; exit 1 }

$libDir = Join-Path $Repo '胡子墨：数据层 + 公共底座\lib'
$cpParts = @(
    (Join-Path $TomcatHome 'lib\servlet-api.jar'),
    (Join-Path $TomcatHome 'lib\jsp-api.jar'),
    (Join-Path $TomcatHome 'lib\el-api.jar')
)
Get-ChildItem $libDir -Filter *.jar -ErrorAction SilentlyContinue | ForEach-Object { $cpParts += $_.FullName }
$cp = $cpParts -join ';'

Push-Location "$BuildRoot\src"
$files = Get-ChildItem -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$files | Set-Content -Path "$BuildRoot\srcs.txt" -Encoding ASCII
$javacExe = Join-Path $JavaHome 'bin\javac.exe'
$out = & $javacExe -source 1.8 -target 1.8 -encoding UTF-8 -nowarn -cp $cp -d "$BuildRoot\out" "@$BuildRoot\srcs.txt" 2>&1
Pop-Location
$classCount = (Get-ChildItem "$BuildRoot\out" -Recurse -Filter *.class -ErrorAction SilentlyContinue | Measure-Object).Count
if ($classCount -eq 0) {
    Write-Err2 "编译失败，输出如下："
    $out | Select-Object -First 25 | ForEach-Object { Write-Host "    $_" -ForegroundColor Red }
    Read-Host "按回车退出"
    exit 1
}
if ($out) { Write-Warn2 "编译有警告（不影响运行）" }
Write-Ok "编译完成：$classCount 个 class"

# ---------- 4. 组装部署目录 ----------
Write-Step "组装部署包"
$webapps = Join-Path $TomcatHome 'webapps'
$dest    = Join-Path $webapps 'smart-library'
if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
New-Item -ItemType Directory -Path "$dest\WEB-INF\classes", "$dest\WEB-INF\lib" -Force | Out-Null

Copy-Item "$BuildRoot\out\*" "$dest\WEB-INF\classes\" -Recurse -Force
Copy-Item (Join-Path $Repo 'web\*') $dest -Recurse -Force
Get-ChildItem $libDir -Filter *.jar | Copy-Item -Destination "$dest\WEB-INF\lib\" -Force

# 冯四超模块的 JSP 在其 Servlet 转发路径 /reader/*.jsp 下，需一并带上
$readerDir = Join-Path $Repo '冯四超：读者端账号与检索\web\reader'
if (Test-Path $readerDir) {
    New-Item -ItemType Directory -Path "$dest\reader" -Force | Out-Null
    Copy-Item "$readerDir\*" "$dest\reader\" -Recurse -Force
}

# 配置文件：源码目录优先，缺失时回退到上次部署的副本
$resDir = Join-Path $Repo '胡子墨：数据层 + 公共底座\src\main\resources'
foreach ($cfg in @('db.properties', 'mail.properties')) {
    $fromSrc = Join-Path $resDir $cfg
    if (Test-Path $fromSrc) {
        Copy-Item $fromSrc "$dest\WEB-INF\classes\$cfg" -Force
        Write-Ok "$cfg 已配置"
    } else {
        Write-Warn2 "$cfg 缺失，系统将无法连接数据库或发送邮件"
    }
}
# 清掉临时构建目录
Remove-Item $BuildRoot -Recurse -Force -ErrorAction SilentlyContinue
Write-Ok "部署包已生成"

# ---------- 5. 启动 Tomcat ----------
Write-Step "启动 Tomcat 9"
$env:JAVA_HOME = $JavaHome
$env:CATALINA_HOME = $TomcatHome
Remove-Item Env:\CATALINA_BASE -ErrorAction SilentlyContinue
Start-Process -FilePath (Join-Path $TomcatHome 'bin\catalina.bat') `
              -ArgumentList 'run' -WorkingDirectory (Join-Path $TomcatHome 'bin') `
              -WindowStyle Minimized
Write-Host "    等待服务就绪..." -NoNewline

$url = "http://localhost:$Port$ContextPath/"
$ready = $false
for ($i = 0; $i -lt 40; $i++) {
    Start-Sleep -Seconds 1
    Write-Host "." -NoNewline
    try {
        $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 2 -ErrorAction Stop
        if ($r.StatusCode -eq 200) { $ready = $true; break }
    } catch {
        if ($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 302) { $ready = $true; break }
    }
}
Write-Host ""
if (-not $ready) {
    Write-Warn2 "服务未在 40 秒内就绪，可能启动失败"
    Write-Host "    日志位置：$TomcatHome\logs\catalina.$(Get-Date -Format 'yyyy-MM-dd').log" -ForegroundColor DarkGray
} else {
    Write-Ok "服务已就绪"
}

# ---------- 6. 打开浏览器 ----------
Write-Step "打开系统"
Start-Process $url
Write-Host ""
Write-Host "  地址：$url" -ForegroundColor White
Write-Host "  读者：R20250001 ~ R20250005   密码 123456" -ForegroundColor DarkGray
Write-Host "  管理员：admin / admin123" -ForegroundColor DarkGray
Write-Host ""
Write-Host "  本窗口可以关闭，Tomcat 会继续运行。" -ForegroundColor DarkGray
Write-Host "  要停止服务请双击桌面「停止系统」。" -ForegroundColor DarkGray
Write-Host ""
Start-Sleep -Seconds 3
