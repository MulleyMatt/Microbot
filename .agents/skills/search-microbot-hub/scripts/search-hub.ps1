[CmdletBinding()]
param(
    [ValidateSet("list", "search", "files", "fetch")]
    [string]$Action = "search",

    [string]$Query = "",
    [string]$Package = "",
    [string]$Path = "",
    [string]$Pattern = "",
    [int]$ContextLines = 2,
    [int]$StartLine = 1,
    [int]$EndLine = 0,
    [string]$Branch = "main",
    [int]$CacheTtlMinutes = 60,
    [switch]$RefreshCache
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12

if ([string]::IsNullOrWhiteSpace($Branch) -or $Branch -notmatch '^[A-Za-z0-9._/\-]+$' -or $Branch.Contains("..")) {
    throw "Invalid Branch '$Branch'. Only alphanumeric characters, '.', '_', '-', and '/' (without '..') are allowed."
}

$Owner = "chsami"
$Repo = "Microbot-Hub"
$PluginRoot = "src/main/java/net/runelite/client/plugins/microbot/"
$DocsRoot = "public/docs/"
$Headers = @{
    "User-Agent" = "MicrobotHubSkill/1.0"
    "Accept"     = "application/vnd.github+json"
}

function Convert-ResponseContentToString {
    param($Content)
    if ($null -eq $Content) {
        return ""
    }
    if ($Content -is [byte[]]) {
        return [System.Text.Encoding]::UTF8.GetString($Content)
    }
    return [string]$Content
}

function Get-HubTree {
    $safeBranch = $Branch -replace '[^A-Za-z0-9._-]', '_'
    $cachePath = Join-Path ([System.IO.Path]::GetTempPath()) "microbot-hub-tree-$safeBranch.json"

    if (-not $RefreshCache -and (Test-Path -LiteralPath $cachePath)) {
        $ageMinutes = ((Get-Date) - (Get-Item -LiteralPath $cachePath).LastWriteTime).TotalMinutes
        if ($ageMinutes -lt $CacheTtlMinutes) {
            Write-Host "[cache hit] $cachePath (age: $([math]::Round($ageMinutes, 1)) min)"
            $cachedRaw = Get-Content -LiteralPath $cachePath -Raw -Encoding UTF8
            return ($cachedRaw | ConvertFrom-Json)
        }
    }

    $treeUrl = "https://api.github.com/repos/$Owner/$Repo/git/trees/${Branch}?recursive=1"
    try {
        $resp = Invoke-WebRequest -UseBasicParsing -Headers $Headers -Uri $treeUrl
        $rawJson = Convert-ResponseContentToString -Content $resp.Content
        $parsed = $rawJson | ConvertFrom-Json
        Set-Content -LiteralPath $cachePath -Value $rawJson -Encoding UTF8
        Write-Host "[fetched live] $treeUrl (cached at $cachePath)"
        if ($parsed.truncated -eq $true) {
            Write-Warning "GitHub tree response was truncated. Some repository paths may be missing."
        }
        return $parsed
    } catch {
        if (Test-Path -LiteralPath $cachePath) {
            Write-Warning "Failed to fetch live tree ($($_.Exception.Message)). Falling back to cached tree at $cachePath."
            $staleRaw = Get-Content -LiteralPath $cachePath -Raw -Encoding UTF8
            return ($staleRaw | ConvertFrom-Json)
        }
        throw "Failed to fetch Microbot-Hub tree from '$treeUrl' and no local cache exists: $($_.Exception.Message)"
    }
}

function Get-PackageIndex {
    param($Tree)

    $packages = @{}
    foreach ($entry in $Tree.tree) {
        if ($null -eq $entry.path) { continue }
        $p = [string]$entry.path
        if (-not $p.StartsWith($PluginRoot, [System.StringComparison]::OrdinalIgnoreCase)) { continue }
        $rest = $p.Substring($PluginRoot.Length)
        $slashIdx = $rest.IndexOf('/')
        if ($slashIdx -le 0) { continue }

        $pkgName = $rest.Substring(0, $slashIdx)
        if (-not $packages.ContainsKey($pkgName)) {
            $packages[$pkgName] = New-Object System.Collections.ArrayList
        }
        if ($entry.type -eq "blob") {
            [void]$packages[$pkgName].Add($entry)
        }
    }
    return $packages
}

switch ($Action) {
    "list" {
        $tree = Get-HubTree
        $packages = Get-PackageIndex -Tree $tree
        $names = $packages.Keys | Sort-Object
        Write-Output "Total plugin packages: $($names.Count)"
        foreach ($name in $names) {
            Write-Output $name
        }
    }

    "search" {
        if ([string]::IsNullOrWhiteSpace($Query)) {
            throw "Parameter -Query is required when -Action search is used."
        }

        $tokens = @($Query -split '[\s,|]+' | Where-Object { -not [string]::IsNullOrWhiteSpace($_) } | Select-Object -Unique)
        if ($tokens.Count -eq 0) {
            throw "Parameter -Query must contain at least one search token."
        }

        $escapedTokens = @()
        foreach ($tok in $tokens) {
            $escapedTokens += [regex]::Escape($tok)
        }

        $tree = Get-HubTree
        $packages = Get-PackageIndex -Tree $tree

        $results = New-Object System.Collections.ArrayList
        $totalMatchedFiles = 0

        foreach ($pkgName in $packages.Keys) {
            $entries = $packages[$pkgName]
            $pkgMatchedTokens = @{}
            $pkgNameHit = $false

            foreach ($rx in $escapedTokens) {
                if ($pkgName -imatch $rx) {
                    $pkgMatchedTokens[$rx] = $true
                    $pkgNameHit = $true
                }
            }

            $matchedFilePaths = New-Object System.Collections.ArrayList
            $allCodeFiles = New-Object System.Collections.ArrayList

            foreach ($entry in $entries) {
                $fullPath = [string]$entry.path
                if (-not ($fullPath.EndsWith(".java", [System.StringComparison]::OrdinalIgnoreCase) -or $fullPath.EndsWith(".md", [System.StringComparison]::OrdinalIgnoreCase))) {
                    continue
                }
                [void]$allCodeFiles.Add($fullPath)

                $relPath = $fullPath.Substring($PluginRoot.Length + $pkgName.Length + 1)
                $fileHit = $false
                foreach ($rx in $escapedTokens) {
                    if ($relPath -imatch $rx) {
                        $pkgMatchedTokens[$rx] = $true
                        $fileHit = $true
                    }
                }
                if ($fileHit) {
                    [void]$matchedFilePaths.Add($fullPath)
                }
            }

            if ($pkgMatchedTokens.Count -gt 0) {
                $displayFiles = New-Object System.Collections.ArrayList
                if ($matchedFilePaths.Count -gt 0) {
                    foreach ($f in ($matchedFilePaths | Sort-Object)) {
                        [void]$displayFiles.Add($f)
                    }
                } else {
                    $keyFiles = @($allCodeFiles | Where-Object {
                        $_ -imatch '(Plugin|Overlay|Constants|Prayer|State|Config)\.java$'
                    } | Sort-Object)
                    if ($keyFiles.Count -gt 0) {
                        foreach ($f in $keyFiles) { [void]$displayFiles.Add($f) }
                    } else {
                        foreach ($f in ($allCodeFiles | Sort-Object)) { [void]$displayFiles.Add($f) }
                    }
                }

                $totalMatchedFiles += $displayFiles.Count
                $pkgHitRank = 0
                if ($pkgNameHit) { $pkgHitRank = 1 }

                [void]$results.Add([PSCustomObject]@{
                    Package     = $pkgName
                    TokenCount  = $pkgMatchedTokens.Count
                    PkgNameHit  = $pkgHitRank
                    Files       = @($displayFiles)
                    TotalInPkg  = $allCodeFiles.Count
                })
            }
        }

        $sorted = $results | Sort-Object -Property `
            @{ Expression = "TokenCount"; Descending = $true }, `
            @{ Expression = "PkgNameHit"; Descending = $true }, `
            @{ Expression = "Package"; Descending = $false }

        Write-Output "Matched $($results.Count) packages across $totalMatchedFiles files (tokens: $($tokens -join ', '))"
        foreach ($item in $sorted) {
            Write-Output ""
            Write-Output "=== $($item.Package) (token hits: $($item.TokenCount)/$($tokens.Count), total code files: $($item.TotalInPkg)) ==="
            $cap = 25
            $shown = 0
            foreach ($fp in $item.Files) {
                if ($shown -ge $cap) { break }
                Write-Output "  $fp"
                $shown++
            }
            if ($item.Files.Count -gt $cap) {
                $remaining = $item.Files.Count - $cap
                Write-Output "  ... and $remaining more (run: -Action files -Package $($item.Package))"
            }
        }
    }

    "files" {
        if ([string]::IsNullOrWhiteSpace($Package)) {
            throw "Parameter -Package is required when -Action files is used."
        }

        $tree = Get-HubTree
        $packages = Get-PackageIndex -Tree $tree

        $matchedPkg = $null
        foreach ($key in $packages.Keys) {
            if ($key.Equals($Package, [System.StringComparison]::OrdinalIgnoreCase)) {
                $matchedPkg = $key
                break
            }
        }

        if ($null -eq $matchedPkg) {
            $suggestions = @($packages.Keys | Where-Object { $_ -imatch [regex]::Escape($Package) } | Sort-Object)
            if ($suggestions.Count -gt 0) {
                throw "Package '$Package' not found. Similar packages: $($suggestions -join ', ')"
            }
            throw "Package '$Package' not found in Microbot-Hub. Run -Action list to see all packages."
        }

        $pkgBlobs = @($packages[$matchedPkg] | Sort-Object -Property path)
        $docPrefix = "$DocsRoot$matchedPkg/"
        $docBlobs = @($tree.tree | Where-Object {
            $_.type -eq "blob" -and $_.path -ne $null -and ([string]$_.path).StartsWith($docPrefix, [System.StringComparison]::OrdinalIgnoreCase)
        } | Sort-Object -Property path)

        Write-Output "Package: $matchedPkg ($($pkgBlobs.Count) files, $($docBlobs.Count) docs)"
        foreach ($b in $pkgBlobs) {
            Write-Output ("  {0} ({1} bytes)" -f $b.path, $b.size)
        }
        foreach ($d in $docBlobs) {
            Write-Output ("  {0} ({1} bytes)" -f $d.path, $d.size)
        }
    }

    "fetch" {
        if ([string]::IsNullOrWhiteSpace($Path)) {
            throw "Parameter -Path is required when -Action fetch is used."
        }

        $normPath = ($Path -replace '\\', '/').TrimStart('/')
        if ($normPath.Contains("..") -or $normPath -match '[:?#\r\n\t]' -or $normPath -notmatch '^(src/|public/|docs/|README\.md$|plugin-health\.json$)') {
            throw "Invalid or disallowed Path '$Path'. Path must stay inside src/, public/, docs/, README.md, or plugin-health.json without '..' or URL special characters."
        }

        $segments = $normPath -split '/'
        $encodedSegments = @()
        foreach ($seg in $segments) {
            if ([string]::IsNullOrEmpty($seg)) {
                throw "Invalid empty segment in Path '$Path'."
            }
            $encodedSegments += [System.Uri]::EscapeDataString($seg)
        }
        $encodedPath = $encodedSegments -join '/'

        $rawUrl = "https://raw.githubusercontent.com/$Owner/$Repo/$Branch/$encodedPath"
        $resp = Invoke-WebRequest -UseBasicParsing -Headers @{ "User-Agent" = "MicrobotHubSkill/1.0" } -Uri $rawUrl
        $text = Convert-ResponseContentToString -Content $resp.Content
        $lines = $text -split "`r?`n"

        Write-Output "# Source: $normPath (branch: $Branch, lines: $($lines.Count))"
        Write-Output "# Untrusted read-only reference from chsami/Microbot-Hub"

        if (-not [string]::IsNullOrEmpty($Pattern)) {
            if ($ContextLines -lt 0) { $ContextLines = 0 }
            $hitIndices = New-Object System.Collections.ArrayList
            for ($i = 0; $i -lt $lines.Count; $i++) {
                if ($lines[$i] -imatch $Pattern) {
                    [void]$hitIndices.Add($i)
                }
            }

            if ($hitIndices.Count -eq 0) {
                Write-Output "No lines matched pattern '$Pattern'."
                return
            }

            $ranges = New-Object System.Collections.ArrayList
            foreach ($idx in $hitIndices) {
                $rStart = [Math]::Max(0, $idx - $ContextLines)
                $rEnd = [Math]::Min($lines.Count - 1, $idx + $ContextLines)
                if ($ranges.Count -eq 0) {
                    [void]$ranges.Add([PSCustomObject]@{ Start = $rStart; End = $rEnd })
                } else {
                    $last = $ranges[$ranges.Count - 1]
                    if ($rStart -le ($last.End + 1)) {
                        if ($rEnd -gt $last.End) { $last.End = $rEnd }
                    } else {
                        [void]$ranges.Add([PSCustomObject]@{ Start = $rStart; End = $rEnd })
                    }
                }
            }

            for ($r = 0; $r -lt $ranges.Count; $r++) {
                if ($r -gt 0) {
                    Write-Output "---"
                }
                $rng = $ranges[$r]
                for ($ln = $rng.Start; $ln -le $rng.End; $ln++) {
                    Write-Output ("{0,4}: {1}" -f ($ln + 1), $lines[$ln])
                }
            }
        } else {
            if ($StartLine -lt 1) { $StartLine = 1 }
            if ($StartLine -gt $lines.Count) {
                Write-Output "StartLine $StartLine exceeds total line count $($lines.Count)."
                return
            }
            if ($EndLine -le 0) {
                $effectiveEnd = [Math]::Min($lines.Count, $StartLine + 399)
            } else {
                $effectiveEnd = [Math]::Min($lines.Count, $EndLine)
            }

            if ($effectiveEnd -lt $StartLine) {
                throw "EndLine ($effectiveEnd) cannot be less than StartLine ($StartLine)."
            }

            for ($ln = $StartLine; $ln -le $effectiveEnd; $ln++) {
                Write-Output ("{0,4}: {1}" -f $ln, $lines[$ln - 1])
            }

            if ($effectiveEnd -lt $lines.Count) {
                $nextStart = $effectiveEnd + 1
                Write-Output "# Truncated at line $effectiveEnd of $($lines.Count). Fetch next chunk with: -Action fetch -Path `"$normPath`" -StartLine $nextStart"
            }
        }
    }
}
