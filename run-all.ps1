Write-Host "Running Java baselines..."
Push-Location ".\java"
powershell -ExecutionPolicy Bypass -File .\run-java.ps1
Pop-Location

Write-Host "Running Python baselines..."
Push-Location ".\python"
powershell -ExecutionPolicy Bypass -File .\run-python.ps1
Pop-Location

Write-Host "Running OR-Tools models..."
Push-Location ".\ortools-python"
powershell -ExecutionPolicy Bypass -File .\run-ortools-python.ps1
Pop-Location

Write-Host "Running OR-Tools Java models..."
Push-Location ".\ortools-java"
powershell -ExecutionPolicy Bypass -File .\run-ortools-java.ps1
Pop-Location

Write-Host "Completed all runs."
