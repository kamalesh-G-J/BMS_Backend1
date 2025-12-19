# BookMyShow Backend - Quick Setup for Render

Write-Host "🎬 BookMyShow Backend - Git Setup for Render" -ForegroundColor Cyan
Write-Host "=============================================" -ForegroundColor Cyan
Write-Host ""

# Check if git is installed
try {
    git --version | Out-Null
} catch {
    Write-Host "❌ Git is not installed!" -ForegroundColor Red
    Write-Host "Please install Git from: https://git-scm.com/download/win" -ForegroundColor Yellow
    exit 1
}

Write-Host "✅ Git is installed" -ForegroundColor Green
Write-Host ""

# Navigate to backend-deploy folder
$backendPath = "D:\System Design\BookMyShow\backend-deploy"
if (-not (Test-Path $backendPath)) {
    Write-Host "❌ Backend folder not found at: $backendPath" -ForegroundColor Red
    exit 1
}

Set-Location $backendPath
Write-Host "📁 Working directory: $backendPath" -ForegroundColor Cyan
Write-Host ""

# Initialize git repository
Write-Host "📦 Initializing Git repository..." -ForegroundColor Yellow
if (Test-Path .git) {
    Write-Host "⚠️  Git repository already exists" -ForegroundColor Yellow
} else {
    git init
    Write-Host "✅ Git repository initialized" -ForegroundColor Green
}
Write-Host ""

# Show files to be committed
Write-Host "📋 Files prepared for deployment:" -ForegroundColor Cyan
Write-Host "  - SimpleAPI.java (Backend API)" -ForegroundColor White
Write-Host "  - Dockerfile (Container configuration)" -ForegroundColor White
Write-Host "  - render.yaml (Render configuration)" -ForegroundColor White
Write-Host "  - .renderignore (Deployment exclusions)" -ForegroundColor White
Write-Host "  - README.md (Documentation)" -ForegroundColor White
Write-Host "  - .gitignore (Git exclusions)" -ForegroundColor White
Write-Host ""

# Stage files
Write-Host "📦 Staging files for commit..." -ForegroundColor Yellow
git add . 2>$null
Write-Host "✅ Files staged" -ForegroundColor Green
Write-Host ""

# Check git status
Write-Host "📊 Git Status:" -ForegroundColor Cyan
git status --short
Write-Host ""

# Prompt for GitHub username
Write-Host "🔗 GitHub Setup" -ForegroundColor Cyan
Write-Host "===============" -ForegroundColor Cyan
$username = Read-Host "Enter your GitHub username"

if ([string]::IsNullOrWhiteSpace($username)) {
    Write-Host "❌ Username cannot be empty!" -ForegroundColor Red
    exit 1
}

$repoName = "bookmyshow-backend"
$repoUrl = "https://github.com/$username/$repoName.git"

Write-Host ""
Write-Host "📝 Next Steps:" -ForegroundColor Yellow
Write-Host "=============" -ForegroundColor Yellow
Write-Host ""
Write-Host "1. Create a new GitHub repository:" -ForegroundColor White
Write-Host "   - Go to: https://github.com/new" -ForegroundColor Cyan
Write-Host "   - Repository name: $repoName" -ForegroundColor Cyan
Write-Host "   - Keep it Public or Private (your choice)" -ForegroundColor White
Write-Host "   - DO NOT initialize with README" -ForegroundColor Red
Write-Host "   - Click 'Create repository'" -ForegroundColor White
Write-Host ""
Write-Host "2. After creating the repository, press Enter to continue..." -ForegroundColor Yellow
$null = Read-Host

Write-Host ""
Write-Host "🚀 Committing and Pushing to GitHub..." -ForegroundColor Yellow

# Commit
Write-Host "📝 Creating commit..." -ForegroundColor White
git commit -m "Initial commit: BookMyShow Backend API for Render" 2>&1 | Out-Null

# Configure branch
Write-Host "🌿 Setting up main branch..." -ForegroundColor White
git branch -M main 2>&1 | Out-Null

# Add remote
Write-Host "🔗 Adding remote repository..." -ForegroundColor White
git remote remove origin 2>&1 | Out-Null
git remote add origin $repoUrl 2>&1 | Out-Null

# Push
Write-Host "⬆️  Pushing to GitHub..." -ForegroundColor White
Write-Host ""
git push -u origin main

if ($LASTEXITCODE -eq 0) {
    Write-Host ""
    Write-Host "✅ Successfully pushed to GitHub!" -ForegroundColor Green
    Write-Host ""
    Write-Host "🎉 Your backend repository is ready!" -ForegroundColor Cyan
    Write-Host ""
    Write-Host "📍 Repository URL: https://github.com/$username/$repoName" -ForegroundColor Cyan
    Write-Host ""
    Write-Host "🚀 Next: Deploy to Render" -ForegroundColor Yellow
    Write-Host "=========================" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "1. Go to: https://dashboard.render.com/" -ForegroundColor White
    Write-Host "2. Click 'New +' → 'Blueprint'" -ForegroundColor White
    Write-Host "3. Connect your GitHub account" -ForegroundColor White
    Write-Host "4. Select: $username/$repoName" -ForegroundColor Cyan
    Write-Host "5. Click 'Apply'" -ForegroundColor White
    Write-Host "6. Wait 3-5 minutes for deployment ☕" -ForegroundColor White
    Write-Host ""
    Write-Host "📖 Your backend will be live at:" -ForegroundColor Cyan
    Write-Host "   https://bookmyshow-backend-xxxx.onrender.com" -ForegroundColor White
    Write-Host ""
    Write-Host "📖 For detailed instructions, see: README.md" -ForegroundColor Cyan
    Write-Host ""
} else {
    Write-Host ""
    Write-Host "❌ Failed to push to GitHub" -ForegroundColor Red
    Write-Host ""
    Write-Host "Common issues:" -ForegroundColor Yellow
    Write-Host "1. Repository doesn't exist - create it at: https://github.com/new" -ForegroundColor White
    Write-Host "2. Wrong username - check your GitHub username" -ForegroundColor White
    Write-Host "3. Authentication failed - you may need to set up Git credentials" -ForegroundColor White
    Write-Host ""
    Write-Host "Manual push command:" -ForegroundColor Cyan
    Write-Host "git push -u origin main" -ForegroundColor White
    Write-Host ""
}

Write-Host "Press any key to exit..." -ForegroundColor Gray
$null = $Host.UI.RawUI.ReadKey("NoEcho,IncludeKeyDown")
