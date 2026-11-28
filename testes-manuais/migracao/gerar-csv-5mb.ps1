# Gera um CSV de clientes (CUSTOMER) com ~5 MB e CPFs válidos, para testar o upload de import pelo gateway (item 1).
# Uso:  powershell -File .\gerar-csv-5mb.ps1            (grava clientes-5mb.csv ao lado do script)
#       powershell -File .\gerar-csv-5mb.ps1 -Linhas 100 (arquivo pequeno, para fumaça)
param(
    [int]$Linhas = 30000,                       # < 50.000 (Constants.IMPORT_MAX_LINHAS)
    [string]$Saida = (Join-Path $PSScriptRoot 'clientes-5mb.csv')
)

function Novo-Cpf([long]$n) {
    $d = ($n.ToString('000000000')).ToCharArray() | ForEach-Object { [int]::Parse($_) }
    foreach ($tam in 10, 11) {
        $soma = 0
        for ($i = 0; $i -lt $tam - 1; $i++) { $soma += $d[$i] * ($tam - $i) }
        $r = ($soma * 10) % 11; if ($r -eq 10) { $r = 0 }
        $d += $r
    }
    ($d -join '')
}

# Colunas exatas do modelo CUSTOMER 1.0 (migracao-schema-001): tipo, nome_razao, apelido_fantasia, documento, rg, data_nascimento, ind_ie_dest, ativo
$enc = New-Object System.Text.UTF8Encoding($false)
$sw = New-Object System.IO.StreamWriter($Saida, $false, $enc)
$sw.WriteLine('tipo,nome_razao,apelido_fantasia,documento,rg,data_nascimento,ind_ie_dest,ativo')
$base = 'Cliente de teste de carga do import ' + ('x' * 90)
for ($i = 1; $i -le $Linhas; $i++) {
    $cpf = Novo-Cpf (100000000 + $i * 7)        # 9 dígitos-base distintos => 11 dígitos com DV
    $sw.WriteLine("PF,$base $i,Apelido $i,$cpf,,1990-01-15,9,true")
}
$sw.Close()
$mb = [math]::Round((Get-Item $Saida).Length / 1MB, 2)
Write-Host "Gerado: $Saida ($mb MB, $Linhas linhas)"
