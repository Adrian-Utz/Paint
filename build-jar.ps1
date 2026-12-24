param(
    [Parameter(Mandatory = $true)]
    [string]$JavaFxLib
)

$ErrorActionPreference = 'Stop'
$JavaFxLib = (Resolve-Path -LiteralPath $JavaFxLib).Path
$javaFxBin = Join-Path (Split-Path -Parent $JavaFxLib) 'bin'
$modules = @('javafx.base.jar', 'javafx.graphics.jar', 'javafx.controls.jar')
foreach ($module in $modules) {
    if (-not (Test-Path -LiteralPath (Join-Path $JavaFxLib $module) -PathType Leaf)) {
        throw "Missing JavaFX library: $module"
    }
}
if (-not (Test-Path -LiteralPath (Join-Path $javaFxBin 'glass.dll') -PathType Leaf)) {
    throw "Missing Windows JavaFX native libraries in $javaFxBin"
}

$staging = Join-Path ([System.IO.Path]::GetTempPath()) ("paint-build-" + [guid]::NewGuid().ToString())
$classes = Join-Path $staging 'classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
try {
    $sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'myPaint') -Recurse -Filter '*.java' |
        ForEach-Object { $_.FullName })
    & javac --release 25 --module-path $JavaFxLib --add-modules javafx.controls -d $classes $sources
    if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }

    Push-Location $classes
    try {
        foreach ($module in $modules) {
            & jar --extract --file (Join-Path $JavaFxLib $module)
            if ($LASTEXITCODE -ne 0) { throw "Failed to extract $module." }
        }
    } finally {
        Pop-Location
    }
    Remove-Item -LiteralPath (Join-Path $classes 'module-info.class') -Force
    Copy-Item -Path (Join-Path $javaFxBin '*.dll') -Destination $classes
    Copy-Item -LiteralPath (Join-Path $JavaFxLib 'javafx.properties') -Destination $classes

    $jar = Join-Path $staging 'Paint.jar'
    & jar --create --file $jar --main-class myPaint.MainClass -C $classes .
    if ($LASTEXITCODE -ne 0) { throw 'JAR packaging failed.' }
    Copy-Item -LiteralPath $jar -Destination (Join-Path $PSScriptRoot 'Paint.jar') -Force
    Write-Output 'Created Paint.jar with Windows JavaFX libraries.'
} finally {
    Remove-Item -LiteralPath $staging -Recurse -Force
}
