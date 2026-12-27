# ============================================================
# 智慧图书借阅系统 · 一键配置 IDEA 工程（给别的电脑用）
#
# 为什么需要它：仓库的 .gitignore 排除了 .idea/ 和 *.iml，
# 所以别人 clone 下来的只有源码目录，IDEA 打开是一堆普通文件夹，
# 不认源码根、不认 jar、没有 web facet，Tomcat 也跑不起来。
# 这个脚本会在本机现场生成一套只含相对路径的工程配置。
#
# 用法（Windows PowerShell 5.1+，在仓库根目录执行）：
#   powershell -ExecutionPolicy Bypass -File .\配置IDEA工程.ps1
#   powershell -ExecutionPolicy Bypass -File .\配置IDEA工程.ps1 -JavaHome "C:\Program Files\Java\jdk1.8.0_212" `
#                                 -TomcatHome "C:\Program Files\Apache Software Foundation\Tomcat 8.5"
#
# 只写 .idea/ 与 smart-library.iml，不碰源码，不改 .gitignore。
# ============================================================

param(
    [string]$Repo = $PSScriptRoot,
    [string]$JavaHome,
    [string]$TomcatHome
)

$ErrorActionPreference = "Stop"

function Write-Step($text) { Write-Host "==> $text" }

# ---------- 1. 找 JDK 8 ----------
Write-Step "定位 JDK 8"
if (-not $JavaHome) {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    $globs = @(
        "C:\Program Files\Java\jdk1.8*",
        "C:\Program Files\Java\jdk-8*",
        "C:\Program Files\Eclipse Adoptium\jdk-8*",
        "C:\Program Files\Amazon Corretto\jdk1.8*",
        "C:\Program Files\Zulu\zulu-8*",
        "C:\Program Files (x86)\Java\jdk1.8*",
        "D:\Java\jdk1.8*"
    )
    foreach ($g in $globs) { $candidates += (Get-Item $g -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }) }
    foreach ($c in $candidates) {
        if (-not (Test-Path (Join-Path $c "bin\javac.exe"))) { continue }
        $ver = & (Join-Path $c "bin\javac.exe") -version 2>&1
        if ("$ver" -match "1\.8") { $JavaHome = $c; break }
    }
}
if (-not $JavaHome -or -not (Test-Path (Join-Path $JavaHome "bin\javac.exe"))) {
    throw "没找到 JDK 8。请先装 JDK 8，再用 -JavaHome 指定目录（例如 -JavaHome 'C:\Program Files\Java\jdk1.8.0_212'）。"
}
Write-Host "    JDK 8 = $JavaHome"

# ---------- 2. 找 Tomcat 8.5/9 ----------
Write-Step "定位 Tomcat 8.5/9"
function Test-TomcatWebContainer($dir) {
    if (-not $dir) { return $false }
    if (-not (Test-Path (Join-Path $dir "lib\servlet-api.jar"))) { return $false }
    return (Test-Path (Join-Path $dir "bin\catalina.bat"))
}
if (-not (Test-TomcatWebContainer $TomcatHome)) {
    $tomcatCandidates = @()
    if ($env:CATALINA_HOME) { $tomcatCandidates += $env:CATALINA_HOME }
    $tomcatGlobs = @(
        "C:\Users\*\Tomcat\apache-tomcat-8*",
        "C:\Users\*\Tomcat\apache-tomcat-9*",
        "C:\apache-tomcat-8*",
        "C:\apache-tomcat-9*",
        "D:\apache-tomcat-8*",
        "D:\apache-tomcat-9*",
        "C:\Program Files\Apache Software Foundation\Tomcat 8*",
        "C:\Program Files\Apache Software Foundation\Tomcat 9*",
        "C:\Program Files\Apache Software Foundation\Tomcat8*",
        "C:\Program Files\Apache Software Foundation\Tomcat9*",
        "C:\tomcat\apache-tomcat-8*",
        "C:\tomcat\apache-tomcat-9*",
        "D:\Tomcat\apache-tomcat-8*",
        "D:\Tomcat\apache-tomcat-9*"
    )
    foreach ($g in $tomcatGlobs) { $tomcatCandidates += (Get-Item $g -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }) }
    foreach ($c in $tomcatCandidates) {
        if (Test-TomcatWebContainer $c) { $TomcatHome = $c; break }
    }
}
if (-not (Test-TomcatWebContainer $TomcatHome)) {
    throw @"
没找到 Tomcat 8.5 或 9。请先下载解压（Tomcat 10/11 使用 jakarta.*，本项目不兼容）：
  https://mirrors.tuna.tsinghua.edu.cn/apache/tomcat/tomcat-9/
解压到任意目录，然后：
  powershell -ExecutionPolicy Bypass -File .\配置IDEA工程.ps1 -TomcatHome "C:\Program Files\Apache Software Foundation\Tomcat 8.5"
"@
}
Write-Host "    Tomcat 8.5/9 = $TomcatHome"

# ---------- 3. 读 IDEA 已注册的 JDK 名 / 服务器名 ----------
Write-Step "读取 IDEA 已有配置（用于避免 SDK 与服务器名对不上）"
$ideaJdkName = "1.8"
$ideaServerName = $null
$ideaOptionDirs = Get-ChildItem (Join-Path $env:APPDATA "JetBrains") -Directory -ErrorAction SilentlyContinue |
    ForEach-Object { Join-Path $_.FullName "options" } | Where-Object { Test-Path $_ }

foreach ($dir in $ideaOptionDirs) {
    $jdkTable = Join-Path $dir "jdk.table.xml"
    if (Test-Path $jdkTable) {
        $xml = Get-Content $jdkTable -Raw
        foreach ($m in [regex]::Matches($xml, '(?s)<jdk version="2">.*?</jdk>')) {
            $block = $m.Value
            if ($block -match '<version value="1\.8' ) {
                $nameMatch = [regex]::Match($block, '<name value="([^"]+)"')
                if ($nameMatch.Success) { $ideaJdkName = $nameMatch.Groups[1].Value; break }
            }
        }
    }
    $servers = Join-Path $dir "javaeeAppServers.xml"
    if (Test-Path $servers) {
        $xml = Get-Content $servers -Raw
        foreach ($m in [regex]::Matches($xml, '(?s)<ServerDK NAME="([^"]+)">(.*?)</ServerDK>')) {
            $name = $m.Groups[1].Value
            $homeMatch = [regex]::Match($m.Groups[2].Value, 'name="CATALINA_HOME" value="([^"]*)"')
            if ($homeMatch.Success -and $homeMatch.Groups[1].Value.TrimEnd('/','\') -eq $TomcatHome.TrimEnd('/','\')) {
                $ideaServerName = $name
            }
        }
    }
}
Write-Host "    IDEA 里的 JDK 名 = $ideaJdkName"
if ($ideaServerName) { Write-Host "    IDEA 里的 Tomcat 名 = '$ideaServerName'" }
else { Write-Host "    IDEA 里还没注册这个 Tomcat（下面会告诉你怎么点一下）" }

# ---------- 4. 写配置 ----------
Write-Step "生成 .idea 与 smart-library.iml"
$utf8 = New-Object System.Text.UTF8Encoding($false)
function Save-Text($path, $text) {
    $dir = Split-Path $path -Parent
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
    [System.IO.File]::WriteAllText($path, $text, $utf8)
}

$idea = Join-Path $Repo ".idea"
$tomcatSlash = $TomcatHome.Replace('\', '/')

Save-Text (Join-Path $idea "misc.xml") @"
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="ProjectRootManager" version="2" languageLevel="JDK_1_8" default="true" project-jdk-name="$ideaJdkName" project-jdk-type="JavaSDK">
    <output url="file://`$PROJECT_DIR`$/out" />
  </component>
</project>
"@

Save-Text (Join-Path $idea "modules.xml") @'
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="ProjectModuleManager">
    <modules>
      <module fileurl="file://$PROJECT_DIR$/smart-library.iml" filepath="$PROJECT_DIR$/smart-library.iml" />
    </modules>
  </component>
</project>
'@

Save-Text (Join-Path $idea "vcs.xml") @'
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="VcsDirectoryMappings">
    <mapping directory="$PROJECT_DIR$" vcs="Git" />
  </component>
</project>
'@

Save-Text (Join-Path $idea "encodings.xml") @'
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="Encoding" defaultCharsetForPropertiesFiles="UTF-8">
    <file url="PROJECT" charset="UTF-8" />
  </component>
</project>
'@

# artifact：WEB-INF/lib 里用 file-copy 复制 lib 下全部 jar，不依赖工程库命名
$libJars = Get-ChildItem (Join-Path $Repo "胡子墨：数据层 + 公共底座\lib") -Filter *.jar | ForEach-Object { $_.Name }
$libCopy = ($libJars | ForEach-Object { '          <element id="file-copy" path="$PROJECT_DIR$/胡子墨：数据层 + 公共底座/lib/' + $_ + '" />' }) -join "`n"
Save-Text (Join-Path $idea "artifacts\smart_library_war_exploded.xml") @"
<component name="ArtifactManager">
  <artifact type="exploded-war" name="smart-library:war exploded">
    <output-path>`$PROJECT_DIR`$/out/artifacts/smart_library_war_exploded</output-path>
    <root id="root">
      <element id="javaee-facet-resources" facet="smart-library/web/Web" />
      <element id="directory" name="WEB-INF">
        <element id="directory" name="classes">
          <element id="module-output" name="smart-library" />
        </element>
        <element id="directory" name="lib">
$libCopy
        </element>
      </element>
    </root>
  </artifact>
</component>
"@

# 运行配置：只有在 IDEA 已注册同路径 Tomcat 时才写，避免打开就报“服务器未配置”
if ($ideaServerName) {
    $safeName = ($ideaServerName -replace '[\\/:*?"<>|]', '_')
    Save-Text (Join-Path $idea "runConfigurations\$safeName.xml") @"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="Tomcat - Smart Library" type="#com.intellij.j2ee.web.tomcat.TomcatRunConfigurationFactory" factoryName="Local" APPLICATION_SERVER_NAME="$ideaServerName" ALTERNATIVE_JRE_ENABLED="false">
    <option name="UPDATING_POLICY" value="restart-server" />
    <deployment>
      <artifact name="smart-library:war exploded">
        <settings>
          <option name="CONTEXT_PATH" value="/smart_library" />
        </settings>
      </artifact>
    </deployment>
    <server-settings>
      <option name="BASE_DIRECTORY_NAME" value="smart_library_tomcat" />
    </server-settings>
    <method v="2">
      <option name="Make" enabled="true" />
      <option name="BuildArtifacts" enabled="true" />
    </method>
  </configuration>
</component>
"@
    Write-Host "    已写运行配置（服务器名 '$ideaServerName'）"
}

$iml = @'
<?xml version="1.0" encoding="UTF-8"?>
<module type="JAVA_MODULE" version="4">
  <component name="FacetManager">
    <facet type="web" name="Web">
      <configuration>
        <descriptors>
          <deploymentDescriptor name="web.xml" url="file://$MODULE_DIR$/web/WEB-INF/web.xml" />
        </descriptors>
        <webroots>
          <root url="file://$MODULE_DIR$/web" relative="/" />
          <root url="file://$MODULE_DIR$/冯四超：读者端账号与检索/web" relative="/" />
        </webroots>
        <sourceRoots>
          <root url="file://$MODULE_DIR$/胡子墨：数据层 + 公共底座/src/main/java" />
          <root url="file://$MODULE_DIR$/冯四超：读者端账号与检索/src/main/java" />
          <root url="file://$MODULE_DIR$/卢俊翔：借阅核心业务/src/main/java" />
          <root url="file://$MODULE_DIR$/徐翊晋：信用与罚金/src/main/java" />
          <root url="file://$MODULE_DIR$/黄子健：管理端全量/src/main/java" />
        </sourceRoots>
      </configuration>
    </facet>
  </component>
  <component name="NewModuleRootManager" inherit-compiler-output="true">
    <exclude-output />
    <content url="file://$MODULE_DIR$">
      <sourceFolder url="file://$MODULE_DIR$/胡子墨：数据层 + 公共底座/src/main/java" isTestSource="false" />
      <sourceFolder url="file://$MODULE_DIR$/冯四超：读者端账号与检索/src/main/java" isTestSource="false" />
      <sourceFolder url="file://$MODULE_DIR$/卢俊翔：借阅核心业务/src/main/java" isTestSource="false" />
      <sourceFolder url="file://$MODULE_DIR$/徐翊晋：信用与罚金/src/main/java" isTestSource="false" />
      <sourceFolder url="file://$MODULE_DIR$/黄子健：管理端全量/src/main/java" isTestSource="false" />
      <sourceFolder url="file://$MODULE_DIR$/胡子墨：数据层 + 公共底座/src/main/resources" isTestSource="false" />
      <sourceFolder url="file://$MODULE_DIR$/徐翊晋：信用与罚金/src/test/java" isTestSource="true" />
      <excludeFolder url="file://$MODULE_DIR$/out" />
      <excludeFolder url="file://$MODULE_DIR$/build" />
      <excludeFolder url="file://$MODULE_DIR$/dist" />
      <excludeFolder url="file://$MODULE_DIR$/.selftest" />
    </content>
    <orderEntry type="inheritedJdk" />
    <orderEntry type="sourceFolder" forTests="false" />
    <orderEntry type="module-library" scope="PROVIDED">
      <library name="Tomcat 8.5/9">
        <CLASSES>
          <root url="jar://__TOMCAT__/lib/servlet-api.jar!/" />
          <root url="jar://__TOMCAT__/lib/jsp-api.jar!/" />
          <root url="jar://__TOMCAT__/lib/el-api.jar!/" />
        </CLASSES>
        <JAVADOC />
        <SOURCES />
      </library>
    </orderEntry>
    <orderEntry type="module-library">
      <library name="lib">
        <CLASSES>
          <root url="jar://$MODULE_DIR$/胡子墨：数据层 + 公共底座/lib/mysql-connector-java-8.0.30.jar!/" />
          <root url="jar://$MODULE_DIR$/胡子墨：数据层 + 公共底座/lib/jstl-1.2.jar!/" />
          <root url="jar://$MODULE_DIR$/胡子墨：数据层 + 公共底座/lib/javax.mail-1.6.2.jar!/" />
          <root url="jar://$MODULE_DIR$/胡子墨：数据层 + 公共底座/lib/commons-fileupload-1.5.jar!/" />
          <root url="jar://$MODULE_DIR$/胡子墨：数据层 + 公共底座/lib/commons-io-2.11.0.jar!/" />
        </CLASSES>
        <JAVADOC />
        <SOURCES />
      </library>
    </orderEntry>
  </component>
</module>
'@
Save-Text (Join-Path $Repo "smart-library.iml") $iml.Replace("__TOMCAT__", $tomcatSlash)
Write-Host "    smart-library.iml 已写入（Tomcat 路径按本机实际）"

# ---------- 5. 检查 db.properties ----------
$resDir = Join-Path $Repo "胡子墨：数据层 + 公共底座\src\main\resources"
$dbProps = Join-Path $resDir "db.properties"
if (-not (Test-Path $dbProps)) {
    $example = $dbProps + ".example"
    if (Test-Path $example) {
        Copy-Item $example $dbProps
        Write-Host "    [要做一步] 已从 db.properties.example 复制出 db.properties，请把密码改成本机 MySQL 的 root 密码"
    }
}

Write-Host ""
Write-Host "配置完成。接下来在 IDEA 里：" -ForegroundColor Green
Write-Host "  1) File > Open 选择：$Repo"
Write-Host "  2) 若提示 SDK 未设置：File > Project Structure > SDK 选本机 JDK 1.8（只需一次）"
if (-not $ideaServerName) {
    Write-Host "  3) Settings > Build, Execution, Deployment > Application Servers > + > Tomcat Server"
    Write-Host "     选 Tomcat Home：$TomcatHome"
    Write-Host "     然后在 Run > Edit Configurations > + > Tomcat Server > Local，Deployment 里加 'smart-library:war exploded'，"
    Write-Host "     Application context 填 /smart_library"
} else {
    Write-Host "  3) 直接点右上角运行 'Tomcat - Smart Library' 即可"
}
Write-Host "  浏览器验证：http://localhost:8080/smart_library/env-check"