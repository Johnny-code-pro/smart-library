# 智慧图书借阅系统 · 本地一键编译部署脚本（不需要 IDEA 也能跑）
# 用法：在 PowerShell 7 中执行  pwsh -File D:\course-design\.dev\build-deploy.ps1
# 作用：用 JDK 8 编译 5 个成员目录的 src/main/java，组装 exploded war 到 Tomcat 9 的 webapps，可选重启。
# 说明：只改 Tomcat 部署副本，不动仓库源码；db.properties 未提交时自动从 .example 复制模板（模板里是占位密码，需要自己填）。

param(
    [string]$Repo = "D:\course-design",
    [string]$JavaHome = "",   # 留空则自动探测 JDK 8
    [string]$TomcatHome = "C:\Users\Huangzijian\Tomcat\apache-tomcat-9.0.124",
    [string]$ContextPath = "smart-library",
    [string]$ResourcesDir = "胡子墨：数据层 + 公共底座",
    [switch]$Restart
)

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



if (-not $JavaHome) { $JavaHome = Find-Jdk8 }
if (-not $JavaHome) { throw "找不到 JDK 8，请用 -JavaHome 指定目录" }

$ErrorActionPreference = "Stop"
$war = Join-Path $TomcatHome ("webapps\" + $ContextPath)
$classes = Join-Path $env:TEMP "smart-library-classes"

Write-Host "[1/4] 停止占用 8080 的进程（如果有）"
Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
    ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
Start-Sleep -Seconds 2

Write-Host "[2/4] 编译源码"
if (Test-Path -LiteralPath $classes) { Remove-Item -LiteralPath $classes -Recurse -Force }
New-Item -ItemType Directory -Force -Path $classes | Out-Null

$files = Get-ChildItem $Repo -Directory |
    ForEach-Object { Join-Path $_.FullName "src\main\java" } |
    Where-Object { Test-Path $_ } |
    ForEach-Object { Get-ChildItem $_ -Recurse -Filter *.java } |
    ForEach-Object { $_.FullName.Replace('\', '/') }

if ($files.Count -eq 0) { throw "没找到任何 .java 源文件，检查 -Repo 路径" }

# javac 8 读 argfile 用系统默认编码（中文 Windows 是 GBK），路径含空格必须加引号
$argFile = Join-Path $env:TEMP "smart-library-src.txt"
[System.IO.File]::WriteAllText($argFile, (($files | ForEach-Object { '"' + $_ + '"' }) -join "`r`n"),
    [System.Text.Encoding]::GetEncoding(936))

$cp = (Join-Path $Repo "$ResourcesDir\lib\*") + ";" +
      (Join-Path $TomcatHome "lib\servlet-api.jar") + ";" +
      (Join-Path $TomcatHome "lib\jsp-api.jar")

& (Join-Path $JavaHome "bin\javac.exe") -encoding UTF-8 -source 8 -target 8 -nowarn -d $classes -cp $cp "@$argFile"
if ($LASTEXITCODE -ne 0) { throw "编译失败，退出码 $LASTEXITCODE" }
Write-Host ("      源文件 " + $files.Count + " 个，class " +
    (Get-ChildItem $classes -Recurse -Filter *.class | Measure-Object).Count + " 个")

Write-Host "[3/4] 组装部署目录 $war"
# 已上传的封面存在 webapps 里，重部署前先搬出来，装完再放回，否则每次部署封面全丢
$uploadDir = Join-Path $war "upload"
$uploadBackup = Join-Path $env:TEMP "smart-library-upload-backup"
if (Test-Path -LiteralPath $uploadDir) {
    if (Test-Path -LiteralPath $uploadBackup) { Remove-Item -LiteralPath $uploadBackup -Recurse -Force }
    Move-Item -LiteralPath $uploadDir -Destination $uploadBackup -Force
    Write-Host "      已暂存已有上传文件:" $uploadBackup
}
if (Test-Path -LiteralPath $war) { Remove-Item -LiteralPath $war -Recurse -Force }
New-Item -ItemType Directory -Force -Path $war | Out-Null
Copy-Item (Join-Path $Repo "web\*") $war -Recurse -Force
Copy-Item (Join-Path $Repo "冯四超：读者端账号与检索\web\*") $war -Recurse -Force
if (Test-Path -LiteralPath $uploadBackup) {
    Move-Item -LiteralPath $uploadBackup -Destination (Join-Path $war "upload") -Force
    Write-Host "      已还原上传目录"
}
New-Item -ItemType Directory -Force -Path (Join-Path $war "WEB-INF\classes"), (Join-Path $war "WEB-INF\lib") | Out-Null
Copy-Item "$classes\*" (Join-Path $war "WEB-INF\classes") -Recurse -Force

$dbProps = Join-Path $Repo "$ResourcesDir\src\main\resources\db.properties"
if (-not (Test-Path $dbProps)) {
    $example = $dbProps + ".example"
    if (Test-Path $example) { Copy-Item $example $dbProps }
    Write-Host "      [注意] 缺 db.properties，已从 .example 复制，请把 root 密码改成真实值后重跑"
}
Copy-Item $dbProps (Join-Path $war "WEB-INF\classes")
Copy-Item (Join-Path $Repo "$ResourcesDir\lib\*.jar") (Join-Path $war "WEB-INF\lib")

Write-Host "[4/4] 完成。启动方式："
Write-Host ('      $env:JAVA_HOME="' + $JavaHome + '"; & "' + (Join-Path $TomcatHome "bin\catalina.bat") + '" run')
Write-Host ("      访问 http://localhost:8080/" + $ContextPath + "/env-check 自检")

if ($Restart) {
    $env:JAVA_HOME = $JavaHome
    $env:CATALINA_HOME = $TomcatHome
    $env:CATALINA_BASE = $TomcatHome
    Start-Process -FilePath (Join-Path $TomcatHome "bin\catalina.bat") -ArgumentList "run" -WindowStyle Hidden
    Write-Host "      已后台启动 Tomcat"
}