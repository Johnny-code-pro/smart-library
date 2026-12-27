# -*- coding: utf-8 -*-
"""把 JDK 8 的写死路径改成自动探测，适配任意机器。"""
import io

FUNC = r'''function Find-Jdk8 {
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

'''

NEW_DEPLOY = r'''# JDK 8：自动探测（JAVA_HOME -> 常见目录 -> 目录扫描，并用 release 校验版本）
$JavaHome = Find-Jdk8
if (-not $JavaHome) {
    Bad '找不到 JDK 8。请安装 JDK 8，或在脚本里把 $JavaHome 改成你的 JDK 8 目录（例如 C:\Users\你的用户名\jdk\jdk8u504-b01）'
    Finish 1
}'''

OLD_DEPLOY_END = "if (-not $JavaHome) { $JavaHome = 'C:\\Program Files\\Java\\jdk1.8.0_212' }"
ANCHOR = '# ---------------- 配置区（自动探测，换机器无需修改）----------------'


def patch_deploy():
    p = '部署到云端.ps1'
    s = io.open(p, encoding='utf-8-sig').read()
    start = s.index('# JDK 8：优先环境变量，其次常见安装位置')
    end = s.index(OLD_DEPLOY_END) + len(OLD_DEPLOY_END)
    s = s[:start] + NEW_DEPLOY + s[end:]
    if 'function Find-Jdk8' not in s:
        s = s.replace(ANCHOR, FUNC + ANCHOR, 1)
    io.open(p, 'w', encoding='utf-8', newline='\n').write(s)
    print('已改 部署到云端.ps1')


def patch_start():
    p = '一键更新启动.ps1'
    s = io.open(p, encoding='utf-8-sig').read()
    s = s.replace("$JavaHome   = 'C:\\Users\\Johnny\\jdk\\jdk8u504-b01'",
                  "$JavaHome   = $null   # 由 Find-Jdk8 自动探测")
    old_check = ('if (-not (Test-Path (Join-Path $JavaHome \'bin\\javac.exe\'))) '
                 '{ Write-Err2 "找不到 JDK：$JavaHome"; Read-Host "按回车退出"; exit 1 }')
    new_check = ('$JavaHome = Find-Jdk8\n'
                 'if (-not $JavaHome) { Write-Err2 "找不到 JDK 8，请安装后重试"; '
                 'Read-Host "按回车退出"; exit 1 }')
    if old_check in s:
        s = s.replace(old_check, new_check)
    if 'function Find-Jdk8' not in s:
        s = s.replace('function Write-Step($msg)', FUNC + 'function Write-Step($msg)', 1)
    io.open(p, 'w', encoding='utf-8', newline='\n').write(s)
    print('已改 一键更新启动.ps1')


def patch_env_script():
    p = '.dev/build-deploy.ps1'
    s = io.open(p, encoding='utf-8-sig').read()
    s = s.replace('[string]$JavaHome = "C:\\Program Files\\Java\\jdk1.8.0_212",',
                  '[string]$JavaHome = "",   # 留空则自动探测 JDK 8')
    if 'function Find-Jdk8' not in s:
        # 在 param 块之后插入函数
        idx = s.index(')', s.index('param(')) + 1
        s = s[:idx] + '\n\n' + FUNC + s[idx:]
    s = s.replace('$ErrorActionPreference',
                  'if (-not $JavaHome) { $JavaHome = Find-Jdk8 }\nif (-not $JavaHome) { throw "找不到 JDK 8，请用 -JavaHome 指定目录" }\n\n$ErrorActionPreference', 1)
    io.open(p, 'w', encoding='utf-8', newline='\n').write(s)
    print('已改 .dev/build-deploy.ps1')


if __name__ == '__main__':
    patch_deploy()
    patch_start()
    patch_env_script()