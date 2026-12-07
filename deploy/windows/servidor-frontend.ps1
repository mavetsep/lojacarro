# Servidor de arquivos estaticos minimo para o frontend (usa somente o Windows PowerShell 5.1, que ja vem no Windows 11).
# Chamado pelo iniciar.ps1. Nao precisa de Node, Python, Apache, Nginx nem IIS.
param(
    [Parameter(Mandatory)][string]$Pasta,
    [Parameter(Mandatory)][int]$Porta,
    [string]$Escuta = 'local'    # local = so este computador (localhost e 127.0.0.1) | todos = qualquer endereco (exige PowerShell como administrador)
)
$ErrorActionPreference = 'Stop'
$pasta = (Resolve-Path $Pasta).Path
$tipos = @{
    '.html' = 'text/html; charset=utf-8'; '.js' = 'application/javascript; charset=utf-8'; '.css' = 'text/css; charset=utf-8'
    '.json' = 'application/json; charset=utf-8'; '.svg' = 'image/svg+xml'; '.png' = 'image/png'; '.jpg' = 'image/jpeg'
    '.jpeg' = 'image/jpeg'; '.webp' = 'image/webp'; '.ico' = 'image/x-icon'; '.woff' = 'font/woff'; '.woff2' = 'font/woff2'; '.map' = 'application/json'
}
$ouvinte = New-Object Net.HttpListener
if ($Escuta -eq 'todos') { $ouvinte.Prefixes.Add("http://+:$Porta/") }
else { $ouvinte.Prefixes.Add("http://localhost:$Porta/"); $ouvinte.Prefixes.Add("http://127.0.0.1:$Porta/") }
$ouvinte.Start()
while ($ouvinte.IsListening) {
    $ctx = $ouvinte.GetContext()
    try {
        $rel = [Uri]::UnescapeDataString($ctx.Request.Url.AbsolutePath).TrimStart('/').Replace('/', '\')
        if ($rel -eq '') { $rel = 'index.html' }
        $arquivo = [IO.Path]::GetFullPath((Join-Path $pasta $rel))
        if (-not $arquivo.StartsWith($pasta, [StringComparison]::OrdinalIgnoreCase) -or -not (Test-Path $arquivo -PathType Leaf)) {
            $ctx.Response.StatusCode = 404
        } else {
            $ext = [IO.Path]::GetExtension($arquivo).ToLower()
            $ctx.Response.ContentType = $(if ($tipos.ContainsKey($ext)) { $tipos[$ext] } else { 'application/octet-stream' })
            $ctx.Response.Headers.Add('Cache-Control', 'no-cache')
            $bytes = [IO.File]::ReadAllBytes($arquivo)
            $ctx.Response.ContentLength64 = $bytes.Length
            if ($ctx.Request.HttpMethod -ne 'HEAD') { $ctx.Response.OutputStream.Write($bytes, 0, $bytes.Length) }
        }
    } catch { try { $ctx.Response.StatusCode = 500 } catch {} }
    finally { try { $ctx.Response.Close() } catch {} }
}
