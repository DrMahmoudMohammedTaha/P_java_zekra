# Exports the Shamela .bok books (MS Access files) to JSON lines, reading from temporary copies.
# usage: powershell -File export_bok.ps1 -Source <folder with the books> -Out <empty output folder>
param([Parameter(Mandatory)][string]$Source,[Parameter(Mandatory)][string]$Out)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Web.Extensions
New-Item -ItemType Directory -Force $Out | Out-Null
$js=New-Object System.Web.Script.Serialization.JavaScriptSerializer; $js.MaxJsonLength=[int]::MaxValue
$names=@{'2636'='ibnmajah';'3748'='abudawud';'936'='tirmidhi';'863'='ahmad';'1781'='malik';'890'='nasai_kubra';'946'='muslim'}
Get-ChildItem -Recurse $Source -Filter *.bok | ForEach-Object {
  $tmp=Join-Path $Out 'tmp.mdb'; Copy-Item -LiteralPath $_.FullName $tmp -Force; (Get-Item $tmp).IsReadOnly=$false
  $cn=New-Object System.Data.OleDb.OleDbConnection "Provider=Microsoft.ACE.OLEDB.12.0;Data Source=$tmp;Mode=Read"; $cn.Open()
  try {
    $tables=@($cn.GetSchema('Tables') | Where-Object { $_.TABLE_TYPE -eq 'TABLE' -and $_.TABLE_NAME -match '^(b\d+|t\d+|com)$' } | ForEach-Object { $_.TABLE_NAME })
    $name=$names[(($tables | Where-Object { $_ -match '^b' }) -replace '^b','')]
    if($name){
      $w=New-Object IO.StreamWriter (Join-Path $Out "$name.jsonl"),$false,(New-Object Text.UTF8Encoding $false)
      foreach($t in $tables){
        $q=$cn.CreateCommand(); $q.CommandText="select * from [$t]"; $rd=$q.ExecuteReader()
        while($rd.Read()){ $d=New-Object 'System.Collections.Generic.Dictionary[string,object]'; $d['_t']=$t.Substring(0,1)
          for($k=0;$k -lt $rd.FieldCount;$k++){ $v=$rd.GetValue($k); if($v -is [DBNull]){$v=$null}; $d[$rd.GetName($k)]=$v }
          $w.WriteLine($js.Serialize($d)) }
        $rd.Close() }
      $w.Close(); "exported $name" }
  } finally { $cn.Close() }
  Remove-Item $tmp }
