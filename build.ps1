param(
    [string] $JavaHome,
    [string] $AndroidJar,
    [string] $BuildTools,
    [string] $TestSigningKey,
    [string] $KnowledgeRoot,
    [string] $JingBook
)

$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
if (!$KnowledgeRoot) {
    $documents = Split-Path -Parent (Split-Path -Parent $projectRoot)
    $KnowledgeRoot = Join-Path $documents 'Codex/2026-11-29/1/outputs/六爻古籍AI知识库'
}
$vaultRoot = (Get-Item -LiteralPath $KnowledgeRoot).FullName
if (!$JingBook) { $JingBook = Join-Path (Split-Path -Parent $projectRoot) '京氏易传/京氏易传（四库全书本）.md' }
$jing = Get-Item -LiteralPath $JingBook
$classics = Join-Path $vaultRoot '典籍'
$topics = Join-Path $vaultRoot '专题'
$toolCache = Join-Path $env:TEMP 'liuyao-build-tools'
if (!$JavaHome) {
    $JavaHome = (Get-ChildItem -LiteralPath (Join-Path $toolCache 'java') -Directory | Select-Object -First 1).FullName
}
if (!$AndroidJar) {
    $AndroidJar = (Get-ChildItem -LiteralPath (Join-Path $toolCache 'platforms-android-35') -Filter android.jar -File -Recurse | Select-Object -First 1).FullName
}
if (!$BuildTools) {
    $BuildTools = (Get-ChildItem -LiteralPath (Join-Path $toolCache 'build-tools-35.0.0') -Filter aapt2.exe -File -Recurse | Select-Object -First 1).DirectoryName
}
if (!$TestSigningKey) { $TestSigningKey = Join-Path $toolCache 'liuyao-test.keystore' }

$java = Join-Path $JavaHome 'bin/java.exe'
$javac = Join-Path $JavaHome 'bin/javac.exe'
$jar = Join-Path $JavaHome 'bin/jar.exe'
$keytool = Join-Path $JavaHome 'bin/keytool.exe'
$aapt = Join-Path $BuildTools 'aapt2.exe'
$zipalign = Join-Path $BuildTools 'zipalign.exe'
$d8 = Join-Path $BuildTools 'lib/d8.jar'
$signer = Join-Path $BuildTools 'lib/apksigner.jar'
foreach ($required in @($java, $javac, $jar, $keytool, $AndroidJar, $aapt, $zipalign, $d8, $signer)) {
    if (!(Test-Path -LiteralPath $required -PathType Leaf)) { throw "Missing build tool: $required" }
}

function Invoke-Tool([string] $Executable, [string[]] $Arguments) {
    & $Executable @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Executable returned exit code $LASTEXITCODE" }
}

$markdownVersion = '0.30.0'
$markdownChecksums = [ordered]@{
    'commonmark' = '090F0A758AC2F4F51AA86DFF9DFF0FDF7403666D0EFD29F59886DC8E8B1EAC53'
    'commonmark-ext-gfm-tables' = '5E28B48E66F7697BEE4DFEB4C8F8F08A84A2827D91B53BBD9BD5445E82D14BDA'
    'commonmark-ext-gfm-strikethrough' = '2FED2064AF3114C9FDFE233F9987682AF6B1DA073522879520FDB8593B65C995'
    'commonmark-ext-task-list-items' = 'FC3A2147BC751D8BC9AD814AF8359547B60C8757BE04BE7153EDEFA64DD15CCA'
}
$markdownCache = Join-Path $toolCache "commonmark-$markdownVersion"
New-Item -ItemType Directory -Path $markdownCache -Force | Out-Null
$markdownJars = foreach ($artifact in $markdownChecksums.Keys) {
    $name = "$artifact-$markdownVersion.jar"
    $file = Join-Path $markdownCache $name
    if (!(Test-Path -LiteralPath $file)) {
        Invoke-WebRequest -Uri "https://repo.maven.apache.org/maven2/org/commonmark/$artifact/$markdownVersion/$name" -OutFile $file
    }
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $markdownChecksums[$artifact]) {
        throw "Markdown dependency checksum mismatch: $file"
    }
    $file
}
$markdownClasspath = $markdownJars -join ';'

$stageParent = [IO.Path]::GetFullPath($env:TEMP)
$stage = Join-Path $stageParent ('liuyao-apk-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $stage | Out-Null
try {
    $main = Join-Path $projectRoot 'app/src/main'
    $prepared = @('sources','assets','classes','dex','tests')
    foreach ($directory in $prepared) { New-Item -ItemType Directory -Path (Join-Path $stage $directory) | Out-Null }
    Copy-Item -LiteralPath (Join-Path $main 'res') -Destination $stage -Recurse
    Copy-Item -LiteralPath (Join-Path $main 'AndroidManifest.xml') -Destination $stage
    foreach ($asset in @('solar-terms.tsv','lunar-months.tsv')) {
        Copy-Item -LiteralPath (Join-Path $main "assets/$asset") -Destination (Join-Path $stage 'assets')
    }
    Copy-Item -LiteralPath (Join-Path $vaultRoot 'AI导入/JSONL/figures.jsonl') -Destination (Join-Path $stage 'assets')
    foreach ($fontAsset in @('LiuyaoSerif.ttf','LiuyaoSerif-OFL.txt','LiuyaoKai.ttf','LiuyaoKai-OFL.txt')) {
        Copy-Item -LiteralPath (Join-Path $main "assets/fonts/$fontAsset") -Destination (Join-Path $stage 'assets')
    }
    $javaFiles = Get-ChildItem -LiteralPath (Join-Path $main 'java') -Recurse -Filter '*.java' -File
    foreach ($source in $javaFiles) { Copy-Item -LiteralPath $source.FullName -Destination (Join-Path $stage 'sources') }

    $notes = @(Get-Item -LiteralPath (Join-Path $vaultRoot 'README.md'))
    $notes += Get-ChildItem -LiteralPath $classics,$topics -File -Filter '*.md' -Recurse
    $figures = @(Get-ChildItem -LiteralPath $classics -File -Filter '*.png' -Recurse)
    foreach ($figure in $figures) {
        $relative = $figure.FullName.Substring($vaultRoot.Length + 1)
        $destination = Join-Path $stage "figures/assets/knowledge-images/$relative"
        New-Item -ItemType Directory -Path (Split-Path -Parent $destination) -Force | Out-Null
        Copy-Item -LiteralPath $figure.FullName -Destination $destination
    }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $markdownArchive = [IO.Compression.ZipFile]::OpenRead($markdownJars[0])
    try {
        [IO.Compression.ZipFileExtensions]::ExtractToFile($markdownArchive.GetEntry('META-INF/LICENSE.txt'),
            (Join-Path $stage 'assets/commonmark-LICENSE.txt'))
        $entityPath = 'org/commonmark/internal/util/entities.txt'
        $entityFile = Join-Path $stage "runtime/$entityPath"
        New-Item -ItemType Directory -Path (Split-Path -Parent $entityFile) -Force | Out-Null
        [IO.Compression.ZipFileExtensions]::ExtractToFile($markdownArchive.GetEntry($entityPath), $entityFile)
    } finally { $markdownArchive.Dispose() }
    function Add-KnowledgeText($archive, [string] $path, [string] $text) {
        $entry = $archive.CreateEntry($path)
        $writer = [IO.StreamWriter]::new($entry.Open(), [Text.UTF8Encoding]::new($false))
        try { $writer.Write($text.TrimEnd() + "`n") } finally { $writer.Dispose() }
    }

    $zip = [IO.Compression.ZipFile]::Open((Join-Path $stage 'assets/knowledge.zip'), [IO.Compression.ZipArchiveMode]::Create, [Text.Encoding]::UTF8)
    try {
        foreach ($note in $notes) {
            $part = $note.FullName.Substring($vaultRoot.Length + 1).Replace('\', '/')
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $note.FullName, $part) | Out-Null
        }
        $jingText = [IO.File]::ReadAllText($jing.FullName).Replace("`r`n", "`n")
        $jingRoot = '典籍/京氏易传'
        $jingIndex = "$jingRoot/$($jing.Name)"
        $jingPaths = [ordered]@{}
        $indexLines = [Collections.Generic.List[string]]::new()
        $indexLines.Add('- [提要](提要.md)')
        foreach ($palace in [regex]::Matches($jingText, '(?ms)^### ([乾震坎艮坤巽离兑]宫)[ \t]*\n(.*?)(?=^#{2,3} |\z)')) {
            $palaceName = $palace.Groups[1].Value
            $indexLines.Add("- $palaceName")
            $chapters = [regex]::Matches($palace.Groups[2].Value, '(?ms)^#### ([^\n]+)\n(.*?)(?=^#### |\z)')
            if ($chapters.Count -ne 8) { throw "《京氏易传》$palaceName 应包含八个独立卦节" }
            foreach ($chapter in $chapters) {
                $name = $chapter.Groups[1].Value.Trim()
                if ($jingPaths.Contains($name)) { throw "《京氏易传》重复卦名：$name" }
                $path = "$jingRoot/$palaceName/$name/$name.md"
                $jingPaths.Add($name, $path)
                $indexLines.Add("  - [$name]($palaceName/$name/$name.md)")
                $body = $chapter.Groups[2].Value.Trim()
                Add-KnowledgeText $zip $path "# $name`n`n[返回《京氏易传》目录](/$jingIndex)`n`n$body"
            }
        }
        if ($jingPaths.Count -ne 64) { throw '《京氏易传》应包含六十四卦' }
        $foreword = [regex]::Match($jingText, '(?ms)^## 提要\n.*?(?=^## 卷上\n)')
        $lastVolume = [regex]::Match($jingText, '(?ms)^## 卷下\n.*\z')
        if (!$foreword.Success -or !$lastVolume.Success) { throw '《京氏易传》缺少提要或卷下' }
        $lastText = $lastVolume.Value
        foreach ($name in $jingPaths.Keys) { $lastText = $lastText.Replace("(#$name)", "(/$($jingPaths[$name]))") }
        Add-KnowledgeText $zip "$jingRoot/提要.md" $foreword.Value
        Add-KnowledgeText $zip "$jingRoot/卷下.md" $lastText
        $indexLines.Add('- [卷下与八宫卦序](卷下.md)')
        $intro = [regex]::Split($jingText, '(?m)^## 目录$')[0].TrimEnd()
        $volumeOpenings = [regex]::Matches($jingText, '(?ms)^## 卷[上中]\n.*?(?=^### )')
        $openings = ($volumeOpenings | ForEach-Object { $_.Value.Trim() }) -join "`n`n"
        $directory = $indexLines -join "`n"
        Add-KnowledgeText $zip $jingIndex "$intro`n`n## 目录`n`n$directory`n`n$openings"
    } finally { $zip.Dispose() }

    Push-Location -LiteralPath $stage
    try {
        $inputFiles = @(Get-ChildItem -LiteralPath 'sources' -Filter '*.java' -File | ForEach-Object { 'sources/' + $_.Name })
        Invoke-Tool $javac (@('-encoding','UTF-8','--release','17','-cp',"$AndroidJar;$markdownClasspath",'-d','classes') + $inputFiles)
        $coreTests = Join-Path $projectRoot 'tools/CoreTests.java'
        if (Test-Path -LiteralPath $coreTests) {
            $testJson = Join-Path $toolCache 'json-20250517.jar'
            if (!(Test-Path -LiteralPath $testJson)) {
                Invoke-WebRequest -Uri 'https://repo.maven.apache.org/maven2/org/json/json/20250517/json-20250517.jar' -OutFile $testJson
            }
            if ((Get-FileHash -LiteralPath $testJson -Algorithm SHA256).Hash -ne '3EA61B2A06E31EDF1C91134FE9106B0EBB16628BE169F3DB75BC7A2B06B45796') {
                throw 'JVM test JSON dependency checksum mismatch'
            }
            Copy-Item -LiteralPath $coreTests -Destination 'tests'
            Invoke-Tool $javac @('-encoding','UTF-8','--release','17','-cp',"classes;$markdownClasspath;$testJson",'-d','tests','tests/CoreTests.java')
            Invoke-Tool $java @('-cp',"classes;tests;$markdownClasspath;$testJson",'cn.liuyao.pocket.CoreTests','assets/solar-terms.tsv','assets/lunar-months.tsv','assets/knowledge.zip','assets/figures.jsonl')
        }
        Invoke-Tool $jar @('--create','--file','classes.jar','-C','classes','.')
        Invoke-Tool $java (@('-cp',$d8,'com.android.tools.r8.D8','--min-api','26','--lib',$AndroidJar,'--output','dex','classes.jar') + $markdownJars)
        Invoke-Tool $aapt @('compile','--dir','res','-o','resources.zip')
        Invoke-Tool $aapt @('link','-I',$AndroidJar,'--manifest','AndroidManifest.xml','-A','assets','-o','base.apk','resources.zip')
        Invoke-Tool $jar @('--update','--file','base.apk','-C','dex','classes.dex','-C','runtime','.',
            '-C','figures','assets/knowledge-images')
        Invoke-Tool $zipalign @('-p','-f','4','base.apk','aligned.apk')
        if (!(Test-Path -LiteralPath $TestSigningKey)) {
            Invoke-Tool $keytool @('-genkeypair','-keystore',$TestSigningKey,'-storepass','android','-keypass','android',
                '-alias','androiddebugkey','-dname','CN=Liuyao Test Build','-keyalg','RSA','-keysize','2048','-validity','10000')
        }
        Invoke-Tool $java @('-jar',$signer,'sign','--ks',$TestSigningKey,'--ks-pass','pass:android','--key-pass','pass:android',
            '--ks-key-alias','androiddebugkey','--v4-signing-enabled','false','--out','liuyao.apk','aligned.apk')
        Invoke-Tool $java @('-jar',$signer,'verify','--verbose','liuyao.apk')
        Invoke-Tool $aapt @('dump','badging','liuyao.apk') | Select-Object -First 8
        $output = Join-Path $projectRoot 'dist'
        New-Item -ItemType Directory -Path $output -Force | Out-Null
        Copy-Item -LiteralPath 'liuyao.apk' -Destination (Join-Path $output '六爻随身-安卓.apk') -Force
        "Packaged $($notes.Count + $jingPaths.Count + 3) Markdown notes and $($figures.Count) original diagrams."
    } finally { Pop-Location }
} finally {
    $resolved = (Resolve-Path -LiteralPath $stage).Path
    if ($resolved.StartsWith($stageParent.TrimEnd('\') + '\liuyao-apk-', [StringComparison]::OrdinalIgnoreCase) -and
            (Split-Path -Parent $resolved) -eq $stageParent.TrimEnd('\')) {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}
