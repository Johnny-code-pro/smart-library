# =====================================================================
#  智慧图书借阅系统 · 一键部署到云端
#  流程：拉取同伴代码 -> 全量编译 -> 打包 -> 上传 -> 远端发布 -> 线上体检
#  用法：双击桌面「一键部署云端」快捷方式
# =====================================================================
$ErrorActionPreference = 'Continue'
$ProgressPreference    = 'SilentlyContinue'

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

# ---------------- 配置区（自动探测，换机器无需修改）----------------
$Repo = $PSScriptRoot
if (-not (Test-Path (Join-Path $Repo '.git'))) {
    $Repo = 'D:\course-design'
}
$Remote    = 'ubuntu@<YOUR_SERVER_IP>'
$SiteUrl   = 'https://library.momostation.asia'

# JDK 8：自动探测（JAVA_HOME -> 常见目录 -> 目录扫描，并用 release 校验版本）
$JavaHome = Find-Jdk8
if (-not $JavaHome) {
    Bad '找不到 JDK 8。请安装 JDK 8，或在脚本里把 $JavaHome 改成你的 JDK 8 目录（例如 C:\Users\你的用户名\jdk\jdk8u504-b01）'
    Finish 1
}

# Tomcat lib：找含 servlet-api.jar 的目录
$TomcatLib = $null
$tcCandidates = @(
    'C:\Users\Huangzijian\Tomcat\apache-tomcat-9.0.124\lib',
    'C:\Program Files\Apache Software Foundation\Tomcat 8.5\lib',
    'C:\Program Files\Apache Software Foundation\Tomcat 9.0\lib',
    'C:\Users\Johnny\tomcat\tomcat9\lib'
)
foreach ($c in $tcCandidates) {
    if (Test-Path (Join-Path $c 'servlet-api.jar')) { $TomcatLib = $c; break }
}
if (-not $TomcatLib) {
    $hit = Get-ChildItem "$env:USERPROFILE\Tomcat", 'C:\Program Files\Apache Software Foundation' `
           -Recurse -Filter 'servlet-api.jar' -ErrorAction SilentlyContinue |
           Select-Object -First 1
    if ($hit) { $TomcatLib = $hit.DirectoryName }
}
if (-not $TomcatLib) { $TomcatLib = 'C:\Program Files\Apache Software Foundation\Tomcat 8.5\lib' }

$LibDir = Join-Path $Repo '胡子墨：数据层 + 公共底座\lib'

# SSH 密钥：优先项目专用密钥，其次 id_ed25519 / id_rsa
$SshKey = $null
$keyCandidates = @(
    (Join-Path $env:USERPROFILE '.ssh\tencent_light_id_ed25519'),
    (Join-Path $env:USERPROFILE '.ssh\id_ed25519'),
    (Join-Path $env:USERPROFILE '.ssh\id_rsa')
)
foreach ($k in $keyCandidates) {
    if (Test-Path $k) { $SshKey = $k; break }
}
if (-not $SshKey) { $SshKey = Join-Path $env:USERPROFILE '.ssh\tencent_light_id_ed25519' }

$BuildRoot = Join-Path $env:TEMP 'cldeploy'
$WarFile   = Join-Path $env:TEMP 'cldeploy-out\smart-library.war'
# --------------------------------------------------------

$Host.UI.RawUI.WindowTitle = '智慧图书系统 · 一键部署云端'

function Step($m) { Write-Host ''; Write-Host ('==> ' + $m) -ForegroundColor Cyan }
function Ok($m)   { Write-Host ('    [OK] ' + $m) -ForegroundColor Green }
function Bad($m)  { Write-Host ('    [X]  ' + $m) -ForegroundColor Red }
function Warn($m) { Write-Host ('    [!]  ' + $m) -ForegroundColor Yellow }
function Finish($code, $msg) {
    Write-Host ''
    if ($msg) { Write-Host $msg -ForegroundColor $(if ($code -eq 0) { 'Green' } else { 'Red' }) }
    Write-Host '按回车键关闭...' -ForegroundColor DarkGray
    Read-Host | Out-Null
    exit $code
}

Write-Host '=============================================='
Write-Host '  智慧图书借阅系统 · 部署到云端'
Write-Host '=============================================='
Write-Host ('  目标：' + $SiteUrl) -ForegroundColor DarkGray

# ---------- 0. 环境自检 ----------
Step '检查本机环境'
if (-not (Test-Path (Join-Path $JavaHome 'bin\javac.exe'))) { Bad ('找不到 JDK 8：' + $JavaHome); Finish 1 }
if (-not (Test-Path (Join-Path $Repo '.git'))) { Bad ('仓库路径不对：' + $Repo); Finish 1 }
Ok ('JDK    ' + $JavaHome)
if (Test-Path (Join-Path $TomcatLib 'servlet-api.jar')) {
    Ok ('Tomcat ' + $TomcatLib)
} else {
    Bad ('找不到 servlet-api.jar：' + $TomcatLib); Finish 1
}

$hasKey = Test-Path $SshKey
if ($hasKey) {
    Ok ('SSH 密钥 ' + $SshKey)
} else {
    Warn '本机没有服务器 SSH 密钥，只打包不上传'
    Write-Host '        如需上传，请先在服务器控制台为本机添加公钥，' -ForegroundColor DarkGray
    Write-Host ('        或把私钥放到：' + $SshKey) -ForegroundColor DarkGray
}
Set-Location $Repo

# ---------- 1. 拉取代码 ----------
Step '拉取同伴最新代码'
$ErrorActionPreference = 'SilentlyContinue'
$pull = & git pull --rebase --autostash origin master 2>&1 | Out-String
$pullCode = $LASTEXITCODE
$ErrorActionPreference = 'Continue'
if ($pull -match 'Already up to date') {
    Ok '已是最新，无需更新'
} elseif ($pullCode -eq 0) {
    Ok '已更新到最新代码'
    ($pull -split "`n" | Where-Object { $_ -match 'file.*changed|^\s*\S+\s+\|' } |
        Select-Object -First 8) | ForEach-Object { Write-Host ('    ' + $_.Trim()) -ForegroundColor DarkGray }
} else {
    Warn 'git pull 未成功，将用当前本地代码继续部署'
    & git rebase --abort 2>$null | Out-Null
}

# ---------- 2. 编译 ----------
Step '编译五个模块（JDK 8）'
if (Test-Path $BuildRoot) { Remove-Item $BuildRoot -Recurse -Force }
New-Item -ItemType Directory -Path (Join-Path $BuildRoot 'src'), (Join-Path $BuildRoot 'out') -Force | Out-Null

$modules = @('胡子墨：数据层 + 公共底座','冯四超：读者端账号与检索','卢俊翔：借阅核心业务','徐翊晋：信用与罚金','黄子健：管理端全量')
$idx = 0
foreach ($m in $modules) {
    $src = Join-Path $Repo ($m + '\src\main\java')
    if (Test-Path $src) {
        $idx++
        Copy-Item $src (Join-Path $BuildRoot ('src\m' + $idx)) -Recurse -Force
    }
}
if ($idx -eq 0) { Bad '没有找到任何源码'; Finish 1 }

$cpList = @(
    (Join-Path $TomcatLib 'servlet-api.jar'),
    (Join-Path $TomcatLib 'jsp-api.jar'),
    (Join-Path $TomcatLib 'el-api.jar')
)
Get-ChildItem $LibDir -Filter *.jar -ErrorAction SilentlyContinue | ForEach-Object { $cpList += $_.FullName }
$cp = $cpList -join ';'

$srcDir = Join-Path $BuildRoot 'src'
$outDir = Join-Path $BuildRoot 'out'
$srcTxt = Join-Path $BuildRoot 'srcs.txt'
Push-Location $srcDir
(Get-ChildItem -Recurse -Filter *.java).FullName | Set-Content $srcTxt -Encoding ASCII
$argFile = '@' + $srcTxt
$javacOut = & (Join-Path $JavaHome 'bin\javac.exe') -source 1.8 -target 1.8 -encoding UTF-8 -nowarn -cp $cp -d $outDir $argFile 2>&1
Pop-Location

$classCount = (Get-ChildItem $outDir -Recurse -Filter *.class -ErrorAction SilentlyContinue | Measure-Object).Count
if ($classCount -eq 0) {
    Bad '编译失败，输出如下：'
    $javacOut | Select-Object -First 20 | ForEach-Object { Write-Host ('      ' + $_) -ForegroundColor Red }
    Finish 1
}
Ok ('编译完成 ' + $classCount + ' 个 class')

# ---------- 3. 组装 ----------
Step '组装部署包'
$pkg = Join-Path $BuildRoot 'pkg'
$pkgClasses = Join-Path $pkg 'WEB-INF\classes'
$pkgLib = Join-Path $pkg 'WEB-INF\lib'
New-Item -ItemType Directory -Path $pkgClasses, $pkgLib -Force | Out-Null
Copy-Item (Join-Path $outDir '*') $pkgClasses -Recurse -Force
Copy-Item (Join-Path $Repo 'web\*') $pkg -Recurse -Force
Get-ChildItem $LibDir -Filter *.jar | Copy-Item -Destination $pkgLib -Force

# 冯四超模块 JSP 位于其 Servlet 转发路径 /reader/*.jsp
$readerDir = Join-Path $Repo '冯四超：读者端账号与检索\web\reader'
if (Test-Path $readerDir) {
    $pkgReader = Join-Path $pkg 'reader'
    New-Item -ItemType Directory -Path $pkgReader -Force | Out-Null
    Copy-Item (Join-Path $readerDir '*') $pkgReader -Recurse -Force
}

# 远端发布脚本打进包里，避免两次 scp 触发服务器限流
$deploySrc = Join-Path (Join-Path $Repo 'deploy') 'remote_deploy.py'
if (Test-Path $deploySrc) {
    $pkgDeploy = Join-Path $pkg '_deploy'
    New-Item -ItemType Directory -Path $pkgDeploy -Force | Out-Null
    Copy-Item $deploySrc $pkgDeploy -Force
    Ok '发布脚本已打入包内'
} else {
    Bad ('找不到发布脚本：' + $deploySrc)
    Finish 1
}

foreach ($f in @('db.properties.example','mail.properties.example')) {
    $src = Join-Path (Join-Path $Repo '胡子墨：数据层 + 公共底座\src\main\resources') $f
    if (Test-Path $src) { Copy-Item $src $pkgClasses -Force }
}

$warDir = Split-Path $WarFile -Parent
if (-not (Test-Path $warDir)) { New-Item -ItemType Directory -Path $warDir -Force | Out-Null }
if (Test-Path $WarFile) { Remove-Item $WarFile -Force }
Push-Location $pkg
& (Join-Path $JavaHome 'bin\jar.exe') cf $WarFile .
Pop-Location
$sizeMb = [math]::Round((Get-Item $WarFile).Length / 1MB, 1)
Ok ('打包完成 ' + $sizeMb + ' MB')
Ok ('部署包位置：' + $WarFile)

# 没有 SSH 密钥就别往下走了，把包留着交给有密钥的人上传
if (-not $hasKey) {
    Write-Host ''
    Write-Host '==============================================' -ForegroundColor Yellow
    Write-Host '  打包成功，但本机没有服务器 SSH 密钥，已跳过上传' -ForegroundColor Yellow
    Write-Host '==============================================' -ForegroundColor Yellow
    Write-Host ''
    Write-Host '  可选做法：' -ForegroundColor White
    Write-Host ('  1) 把 war 交给有密钥的队友：' + $WarFile) -ForegroundColor Gray
    Write-Host '     他执行：scp 该文件 ubuntu@<YOUR_SERVER_IP>:/tmp/smart-library.war' -ForegroundColor DarkGray
    Write-Host '     然后：ssh ubuntu@<YOUR_SERVER_IP> "sudo python3 /tmp/_deploy/remote_deploy.py"' -ForegroundColor DarkGray
    Write-Host '  2) 为本机添加公钥后，重新双击本脚本即可自动上传' -ForegroundColor Gray
    Write-Host ''
    Finish 0
}

# ---------- 4. 上传（只传一次）----------
Step '上传到服务器'
$ErrorActionPreference = 'SilentlyContinue'
$okWar = $false
for ($i = 1; $i -le 3; $i++) {
    $scpOut = & scp -i $SshKey -o StrictHostKeyChecking=no -o ConnectTimeout=20 $WarFile ($Remote + ':/tmp/smart-library.war') 2>&1
    if ($LASTEXITCODE -eq 0) { $okWar = $true; break }
    Warn ('war 上传第 ' + $i + ' 次失败，3 秒后重试')
    if ($scpOut) { Write-Host ('        ' + (($scpOut | Out-String).Trim())) -ForegroundColor DarkGray }
    Start-Sleep -Seconds 3
}
$ErrorActionPreference = 'Continue'
if (-not $okWar) {
    Bad 'war 上传失败（已重试 3 次）'
    Write-Host '    排查：1) 能否访问 <YOUR_SERVER_IP>  2) SSH 密钥是否有效  3) 可能被服务器限流，等 1 分钟再试' -ForegroundColor DarkGray
    Finish 1
}
Ok ('war 已上传（' + $sizeMb + ' MB，内含发布脚本）')

# ---------- 5. 远端发布 ----------
Step '服务器端发布（解压 / 写配置 / 重启）'
# 用 python3 从 war 中取出发布脚本（不依赖 unzip），再执行
# 用 python3 -m zipfile 解包（纯路径参数，避免引号被 PowerShell 吞掉）
$remoteCmd = 'sudo rm -rf /tmp/warx && sudo python3 -m zipfile -e /tmp/smart-library.war /tmp/warx && sudo python3 /tmp/warx/_deploy/remote_deploy.py'

$ErrorActionPreference = 'SilentlyContinue'
$remoteCode = 1
for ($i = 1; $i -le 3; $i++) {
    & ssh -i $SshKey -o StrictHostKeyChecking=no -o ConnectTimeout=20 $Remote $remoteCmd 2>&1 |
        ForEach-Object { Write-Host ('    ' + $_) -ForegroundColor DarkGray }
    $remoteCode = $LASTEXITCODE
    if ($remoteCode -eq 0) { break }
    Warn ('远端发布第 ' + $i + ' 次失败，5 秒后重试')
    Start-Sleep -Seconds 5
}
$ErrorActionPreference = 'Continue'
if ($remoteCode -ne 0) {
    Bad '远端发布失败'
    Write-Host '    排查：ssh 登录服务器执行  sudo journalctl -u smart-library -n 60' -ForegroundColor DarkGray
    Finish 1
}
Ok '服务已重启'

# ---------- 6. 线上体检 ----------
Step '线上体检'
$fail = 0
foreach ($u in @('/', '/login', '/register', '/adminLogin.jsp')) {
    try {
        $r = Invoke-WebRequest -Uri ($SiteUrl + $u) -UseBasicParsing -TimeoutSec 20 -ErrorAction Stop
        Ok ('{0,-18} {1}' -f $u, $r.StatusCode)
    } catch {
        $code = 0
        if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
        if ($code -eq 200 -or $code -eq 302) { Ok ('{0,-18} {1}' -f $u, $code) }
        else { Bad ('{0,-18} {1}' -f $u, $code); $fail++ }
    }
}
# 未登录访问受保护页应被重定向到登录页（跟随跳转后最终地址应含 /login）
try {
    $r = Invoke-WebRequest -Uri ($SiteUrl + '/books') -UseBasicParsing -TimeoutSec 20 -ErrorAction Stop
    $finalUrl = $r.BaseResponse.ResponseUri.AbsoluteUri
    if ($finalUrl -match '/login') {
        Ok ('{0,-18} 重定向到登录页（拦截正常）' -f '/books')
    } else {
        Bad ('{0,-18} 未被拦截，最终地址 ' -f '/books' + $finalUrl)
        $fail++
    }
} catch {
    Bad ('{0,-18} 请求失败' -f '/books')
    $fail++
}

# ---------- 7. 收尾 ----------
Remove-Item $BuildRoot -Recurse -Force -ErrorAction SilentlyContinue
Write-Host ''
if ($fail -eq 0) {
    Write-Host ('  部署成功  ' + $SiteUrl) -ForegroundColor Green
    Write-Host '  读者：R20250001 ~ R20250005 / 123456' -ForegroundColor DarkGray
    Write-Host '  管理员：admin / admin123' -ForegroundColor DarkGray
    Start-Process $SiteUrl
    Write-Host ''
    Write-Host '  浏览器已打开。按回车键关闭本窗口...' -ForegroundColor DarkGray
    Read-Host | Out-Null
} else {
    Finish 1 ('  部署完成但有 ' + $fail + ' 项异常，请检查')
}
