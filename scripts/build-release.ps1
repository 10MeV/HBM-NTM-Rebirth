param([switch]$Online)

$ErrorActionPreference = 'Stop'
$releaseRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
Set-Location -LiteralPath $releaseRoot
$releaseBuild = Join-Path $releaseRoot 'build-release'
$releaseLock = $null
$properties = @{}
foreach ($line in [IO.File]::ReadAllLines((Join-Path $releaseRoot 'gradle.properties'))) {
    if ($line -match '^\s*(mod_id|mod_version)\s*=\s*(\S+)\s*$') { $properties[$Matches[1]] = $Matches[2] }
}
$name = $properties['mod_id'] + '-' + $properties['mod_version'] + '.jar'
$destinationFolder = Join-Path $releaseRoot 'build/release'
$destination = Join-Path $destinationFolder $name

function Get-ReleaseInputSnapshot {
    $snapshot = [Collections.Generic.Dictionary[string, string]]::new([StringComparer]::Ordinal)
    $digest = [Security.Cryptography.SHA256]::Create()
    try {
        # Git ignore rules do not affect Gradle compilation or JAR contents.
        # Editing them during a build must not invalidate the release.
        $files = @('build.gradle', 'settings.gradle', 'gradle.properties',
            'build.bat', 'scripts/build-release.ps1',
            'src/main/resource-aliases.json', 'src/main/obj-model-views.json',
            'LICENSE', 'LICENSE.LESSER', 'NOTICE.md') | ForEach-Object { Join-Path $releaseRoot $_ }
        foreach ($folder in @('src/main/java', 'src/main/resources', 'gradle', 'third_party_licenses')) {
            $files += [IO.Directory]::EnumerateFiles((Join-Path $releaseRoot $folder), '*', [IO.SearchOption]::AllDirectories)
        }
        foreach ($file in ($files | Sort-Object -Unique)) {
            $relative = $file.Substring($releaseRoot.Length).Replace('\', '/')
            $bytes = [IO.File]::ReadAllBytes($file)
            $snapshot.Add($relative, [BitConverter]::ToString($digest.ComputeHash($bytes)).Replace('-', '').ToLowerInvariant())
        }
        return ,$snapshot
    } finally { $digest.Dispose() }
}

function Assert-ReleaseInputsUnchanged($Before, [string]$Phase) {
    $after = Get-ReleaseInputSnapshot
    $changes = @(
        foreach ($path in $Before.Keys) {
            if (!$after.ContainsKey($path)) { "Removed: $path" }
            elseif ($Before[$path] -ne $after[$path]) { "Modified: $path" }
        }
        foreach ($path in $after.Keys) {
            if (!$Before.ContainsKey($path)) { "Added: $path" }
        }
    )
    if ($changes.Count -gt 0) {
        $details = ($changes | Sort-Object | Select-Object -First 20) -join [Environment]::NewLine
        if ($changes.Count -gt 20) { $details += [Environment]::NewLine + "... and $($changes.Count - 20) more." }
        throw "Source/resource inputs changed $Phase; refusing a mixed release; previous release retained.$([Environment]::NewLine)$details"
    }
}

try {
    # This lock belongs only to the release build, never to a running game.
    $releaseLock = [IO.File]::Open((Join-Path $releaseRoot '.hbm-release-build.lock'),
        [IO.FileMode]::OpenOrCreate, [IO.FileAccess]::ReadWrite, [IO.FileShare]::None)
    $previousHash = if (Test-Path -LiteralPath $destination) {
        (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash
    } else { $null }
    $before = Get-ReleaseInputSnapshot

    # Drop only the two verified generated outputs. Keep Forge/Gradle caches,
    # the previous release, diagnostics and all client outputs intact.
    foreach ($relative in @('classes/java/main', 'resources/main')) {
        $target = [IO.Path]::GetFullPath((Join-Path $releaseBuild $relative))
        if (!$target.StartsWith($releaseBuild + [IO.Path]::DirectorySeparatorChar,
                [StringComparison]::OrdinalIgnoreCase)) { throw "Unsafe release output: $target" }
        $cursor = [IO.DirectoryInfo]::new($target)
        while ($cursor.FullName -ne $releaseRoot) {
            if ($cursor.Exists -and ($cursor.Attributes -band [IO.FileAttributes]::ReparsePoint)) {
                throw "Release output must not follow a directory link: $($cursor.FullName)"
            }
            $cursor = $cursor.Parent
            if ($null -eq $cursor) { throw "Release output escapes project: $target" }
        }
        if (Test-Path -LiteralPath $target) { Remove-Item -LiteralPath $target -Recurse -Force }
    }

    # Minecraft 1.20.1's source compile requires the original STB ABI. This is
    # one coherent release-only dependency set, never a mix of native versions;
    # do not change the protected 3.3.6 RDP development-client configuration.
    $buildArguments = @('build', '--no-daemon', '--max-workers=1', '--console=plain',
        '-PhbmBuildDir=build-release', '--project-cache-dir', '.gradle-release',
        '-Plwjgl_version=3.3.1', '-PguiAuditRequireStableSourceSnapshot=true')
    if (!$Online) { $buildArguments += '--offline' }
    & (Join-Path $releaseRoot 'gradlew.bat') @buildArguments
    if ($LASTEXITCODE -ne 0) { throw "Gradle release build failed ($LASTEXITCODE); previous release retained." }
    Assert-ReleaseInputsUnchanged $before 'during build'

    $built = Join-Path $releaseBuild ('release/' + $name)
    if (!(Test-Path -LiteralPath $built)) { throw "Verified production JAR is missing: $built" }

    # Preserve the existing Gradle alias/OBJ/development exclusions. Validate
    # those boundaries again before replacing the user-facing artifact.
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [IO.Compression.ZipFile]::OpenRead($built)
    try {
        $names = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
        $observers = @('ExcavatorRenderAuditEvidence.class', 'ExcavatorRenderAuditEvidence$Snapshot.class',
            'HeatBoilerRenderAuditEvidence.class', 'HeatBoilerRenderAuditEvidence$Snapshot.class')
        foreach ($entry in $archive.Entries) {
            $path = $entry.FullName
            if (!$names.Add($path)) { throw "Duplicate release entry: $path" }
            if ($path -match '^com/hbm/ntm/(development|gametest|datagen)/' -or
                    ($path.StartsWith('com/hbm/ntm/client/audit/') -and !$path.EndsWith('/') -and
                        $observers -notcontains $entry.Name)) { throw "Development-only class in release: $path" }
        }
        foreach ($required in @('META-INF/mods.toml', 'pack.mcmeta', 'META-INF/hbm-resource-aliases.json',
                'META-INF/hbm-obj-model-views.json', 'com/hbm/ntm/HbmNtm.class',
                'com/hbm/ntm/client/particle/PlasmaBlastParticle.class')) {
            if (!$names.Contains($required)) { throw "Required release entry missing: $required" }
        }
    } finally { $archive.Dispose() }

    [void][IO.Directory]::CreateDirectory($destinationFolder)
    $staged = $destination + '.tmp'
    [IO.File]::Copy($built, $staged, $true)
    Assert-ReleaseInputsUnchanged $before 'before publication'
    $currentHash = if (Test-Path -LiteralPath $destination) {
        (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash
    } else { $null }
    if ($currentHash -ne $previousHash) { throw 'Another build published a release concurrently; refusing to overwrite it.' }
    if ([IO.File]::Exists($destination)) {
        $backup = Join-Path $destinationFolder ($name + '.previous')
        [IO.File]::Replace($staged, $destination, $backup)
    } else { [IO.File]::Move($staged, $destination) }
    Write-Host ('Release: ' + $destination)
    Write-Host ('SHA256:  ' + (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash)
    Write-Host 'Complete production build; development/data-generation/audit fixtures remain excluded.'
    exit 0
} catch {
    [Console]::Error.WriteLine($_.Exception.Message)
    exit 1
} finally {
    if ($null -ne $releaseLock) { $releaseLock.Dispose() }
}
