# Creates private ECR repositories for FamilyVault services
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$region = Get-AwsRegion
Write-Host "Region: $region"
Write-Host (Invoke-Aws sts get-caller-identity --output table)

foreach ($svc in $Services) {
    $name = $svc.Name
    $null = Invoke-Aws ecr describe-repositories --repository-names $name --region $region --output json
    if ($LASTEXITCODE -eq 0) {
        Write-Host "Created or exists: $name"
        continue
    }

    $null = Invoke-Aws ecr create-repository `
        --repository-name $name `
        --region $region `
        --image-tag-mutability MUTABLE `
        --image-scanning-configuration "scanOnPush=false" `
        --encryption-configuration "encryptionType=AES256" `
        --tags "Key=Project,Value=FamilyVault" "Key=Phase,Value=4" `
        --output table

    if ($LASTEXITCODE -ne 0) { throw "Failed to create repository $name" }
    Write-Host "Created or exists: $name"
}

Write-Host "ECR repositories ready."
