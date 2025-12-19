# BookMyShow Backend - Fix and Deploy to Render

Write-Host "`n🔧 Fixing Repository Structure for Render" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""

# Ensure we're in the backend-deploy folder
$backendPath = "D:\System Design\BookMyShow\backend-deploy"
Set-Location $backendPath

Write-Host "📁 Current location: $backendPath" -ForegroundColor White
Write-Host ""

# Remove existing git if present
if (Test-Path .git) {
    Write-Host "🗑️  Removing old git repository..." -ForegroundColor Yellow
    Remove-Item -Recurse -Force .git
}

# Initialize fresh git repo
Write-Host "📦 Initializing new Git repository..." -ForegroundColor Yellow
git init

# Show files that will be committed
Write-Host ""
Write-Host "📋 Files to deploy:" -ForegroundColor Cyan
Get-ChildItem -File -Exclude "*.class","*.ps1","*.bat" | ForEach-Object {
    Write-Host "  ✓ $($_.Name)" -ForegroundColor Green
}
Write-Host ""

# Create .gitignore to exclude compiled classes
@"
# Compiled files
*.class

# Logs
*.log
"@ | Out-File -FilePath .gitignore -Encoding UTF8 -Force

# Stage all files
Write-Host "📦 Staging files..." -ForegroundColor Yellow
git add SimpleAPI.java
git add Dockerfile
git add render.yaml
git add .renderignore
git add .gitignore
git add README.md
git add QUICK_START.md

Write-Host "✅ Files staged" -ForegroundColor Green
Write-Host ""

# Show status
Write-Host "📊 Git Status:" -ForegroundColor Cyan
git status --short
Write-Host ""

# Commit
Write-Host "💾 Creating commit..." -ForegroundColor Yellow
git commit -m "BookMyShow Backend API - Ready for Render deployment"

if ($LASTEXITCODE -eq 0) {
    Write-Host "✅ Commit created successfully" -ForegroundColor Green
} else {
    Write-Host "❌ Commit failed" -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "🔗 GitHub Repository Setup" -ForegroundColor Cyan
Write-Host "===========================" -ForegroundColor Cyan
Write-Host ""

# Get GitHub username
$username = Read-Host "Enter your GitHub username"

if ([string]::IsNullOrWhiteSpace($username)) {
    Write-Host "❌ Username cannot be empty!" -ForegroundColor Red
    exit 1
}

$repoName = "BMS_Backend"
$repoUrl = "https://github.com/$username/$repoName.git"

Write-Host ""
Write-Host "📝 Repository Details:" -ForegroundColor Yellow
Write-Host "  Username: $username" -ForegroundColor White
Write-Host "  Repository: $repoName" -ForegroundColor White
Write-Host "  URL: $repoUrl" -ForegroundColor Cyan
Write-Host ""

# Ask if repo exists
Write-Host "❓ Does the repository '$repoName' already exist on GitHub?" -ForegroundColor Yellow
Write-Host "   1. Yes, it exists (I'll force push to update it)" -ForegroundColor White
Write-Host "   2. No, I need to create it first" -ForegroundColor White
Write-Host ""
$choice = Read-Host "Enter choice (1 or 2)"

if ($choice -eq "2") {
    Write-Host ""
    Write-Host "📝 Create Repository First:" -ForegroundColor Yellow
    Write-Host "   1. Go to: https://github.com/new" -ForegroundColor Cyan
    Write-Host "   2. Repository name: $repoName" -ForegroundColor Cyan
    Write-Host "   3. Keep it Public or Private" -ForegroundColor White
    Write-Host "   4. DO NOT initialize with README" -ForegroundColor Red
    Write-Host "   5. Click 'Create repository'" -ForegroundColor White
    Write-Host ""
    Write-Host "After creating the repository, press Enter to continue..." -ForegroundColor Yellow
    $null = Read-Host
}

Write-Host ""
Write-Host "🚀 Pushing to GitHub..." -ForegroundColor Yellow
Write-Host ""

# Set branch to main
git branch -M main

# Remove existing remote if present
git remote remove origin 2>&1 | Out-Null

# Add remote
git remote add origin $repoUrl

# Force push (since we're fixing the structure)
Write-Host "⬆️  Force pushing to GitHub (this will overwrite existing content)..." -ForegroundColor Yellow
git push -f -u origin main

if ($LASTEXITCODE -eq 0) {
    Write-Host ""
    Write-Host "✅ Successfully pushed to GitHub!" -ForegroundColor Green
    Write-Host ""
    Write-Host "🎉 Repository is now correctly structured!" -ForegroundColor Cyan
    Write-Host ""
    Write-Host "📍 Repository URL: https://github.com/$username/$repoName" -ForegroundColor Cyan
    Write-Host ""
    Write-Host "🚀 Next: Deploy to Render" -ForegroundColor Yellow
    Write-Host "=========================" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "1. Go to: https://dashboard.render.com/" -ForegroundColor White
    Write-Host "2. If you already have a service:" -ForegroundColor White
    Write-Host "   - Go to your existing service" -ForegroundColor White
    Write-Host "   - Click 'Manual Deploy' → 'Deploy latest commit'" -ForegroundColor Cyan
    Write-Host ""
    Write-Host "3. If this is a new deployment:" -ForegroundColor White
    Write-Host "   - Click 'New +' → 'Blueprint'" -ForegroundColor White
    Write-Host "   - Select: $username/$repoName" -ForegroundColor Cyan
    Write-Host "   - Click 'Apply'" -ForegroundColor White
    Write-Host ""
    Write-Host "⏱️  Wait 3-5 minutes for deployment" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "📊 Check build logs to ensure Dockerfile is found" -ForegroundColor Cyan
    Write-Host ""
    Write-Host "✅ Your backend will be live at:" -ForegroundColor Green
    Write-Host "   https://bms-backend-xxxx.onrender.com/api/cities" -ForegroundColor White
    Write-Host ""
} else {
    Write-Host ""
    Write-Host "❌ Failed to push to GitHub" -ForegroundColor Red
    Write-Host ""
    Write-Host "Common issues:" -ForegroundColor Yellow
    Write-Host "1. Repository doesn't exist - create it at: https://github.com/new" -ForegroundColor White
    Write-Host "2. Wrong username - verify your GitHub username" -ForegroundColor White
    Write-Host "3. Authentication failed - you may need to configure Git credentials" -ForegroundColor White
    Write-Host ""
    Write-Host "To configure Git credentials:" -ForegroundColor Cyan
    Write-Host "  git config --global user.name 'Your Name'" -ForegroundColor White
    Write-Host "  git config --global user.email 'your@email.com'" -ForegroundColor White
    Write-Host ""
    Write-Host "For GitHub authentication, consider using GitHub CLI or Personal Access Token" -ForegroundColor Yellow
    Write-Host ""
}

Write-Host "Press any key to exit..." -ForegroundColor Gray
$null = $Host.UI.RawUI.ReadKey("NoEcho,IncludeKeyDown")
