# 🎬 BookMyShow Backend - Quick Reference

## 📁 Backend Location
```
D:\System Design\BookMyShow\backend-deploy\
```

## ⚡ Quick Deploy (One Command)

```powershell
cd "D:\System Design\BookMyShow\backend-deploy"
.\setup_git.bat
```

Follow the prompts to push to GitHub, then deploy to Render.

---

## 🚀 Manual Steps

### 1. Push to GitHub (2 min)
```powershell
cd "D:\System Design\BookMyShow\backend-deploy"
git init
git add .
git commit -m "Initial commit"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/bookmyshow-backend.git
git push -u origin main
```

### 2. Deploy to Render (3 min)
1. https://dashboard.render.com/
2. New + → Blueprint
3. Select repository
4. Apply
5. Done!

---

## 🧪 Test Deployment

**Your URL:**
```
https://bookmyshow-backend-xxxx.onrender.com
```

**Test:**
```
https://your-backend.onrender.com/api/cities
```

---

## 📝 Update Backend

```powershell
cd backend-deploy
# Edit SimpleAPI.java
git add .
git commit -m "Update"
git push
```

Auto-redeploys in 2-3 minutes.

---

## 📚 Files in backend-deploy/

- `SimpleAPI.java` - Backend API
- `Dockerfile` - Container config
- `render.yaml` - Render config
- `README.md` - Full guide
- `setup_git.bat` - Quick setup

---

## 🎯 Test Credentials

- Admin: `admin` / `admin123`
- Demo: `demo` / `demo`

---

## 💡 Tips

- Free tier: sleeps after 15 min
- First request: 30-50 sec
- Data: resets on redeploy
- Cost: $0/month

---

**🚀 Start: `cd backend-deploy && .\setup_git.bat`**
