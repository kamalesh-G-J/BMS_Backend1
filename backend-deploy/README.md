# BookMyShow Backend - Deployment Package

This folder contains the backend API for BookMyShow, ready for deployment to Render.

## 📦 Contents

- `SimpleAPI.java` - Standalone Java REST API server (no external dependencies)
- `Dockerfile` - Docker configuration for containerized deployment
- `render.yaml` - Render platform configuration for automated deployment
- `.renderignore` - Files to exclude from deployment
- `.gitignore` - Git ignore rules

## 🚀 Quick Deploy to Render

### Prerequisites
- [GitHub](https://github.com) account
- [Render](https://render.com) account (free tier available)
- Git installed

### Step 1: Push to GitHub

```powershell
cd "D:\System Design\BookMyShow\backend-deploy"

# Initialize git repository
git init

# Add files
git add .

# Commit
git commit -m "Initial commit: BookMyShow Backend API"

# Set branch to main
git branch -M main

# Add remote (replace YOUR_USERNAME with your GitHub username)
git remote add origin https://github.com/YOUR_USERNAME/bookmyshow-backend.git

# Push
git push -u origin main
```

### Step 2: Deploy on Render

#### Option A: Using Blueprint (Automated)
1. Go to [Render Dashboard](https://dashboard.render.com/)
2. Click **"New +"** → **"Blueprint"**
3. Select your GitHub repository
4. Render will detect `render.yaml` and configure automatically
5. Click **"Apply"**
6. Wait 3-5 minutes for deployment

#### Option B: Manual Web Service
1. Go to [Render Dashboard](https://dashboard.render.com/)
2. Click **"New +"** → **"Web Service"**
3. Select your GitHub repository
4. Configure:
   - **Name**: `bookmyshow-backend`
   - **Runtime**: **Docker**
   - **Region**: Singapore (or closest to you)
   - **Instance Type**: **Free**
5. Click **"Create Web Service"**

### Step 3: Get Your API URL

Once deployed, your backend will be available at:
```
https://bookmyshow-backend-xxxx.onrender.com
```

Test it:
```
https://bookmyshow-backend-xxxx.onrender.com/api/cities
```

## 🧪 API Endpoints

### Authentication
- `POST /api/auth/register` - Register new user
- `POST /api/auth/login` - User login
- `POST /api/auth/logout` - Logout
- `GET /api/auth/session` - Check session

### Data
- `GET /api/cities` - List all cities
- `GET /api/movies` - List all movies
- `GET /api/cinemas?city=X` - List cinemas by city
- `GET /api/shows?movieId=X&cinemaId=Y` - Get shows
- `GET /api/seats?showId=X` - Get seat availability

### Booking
- `POST /api/book/lock` - Lock seats (5-minute hold)
- `POST /api/book/confirm` - Confirm booking
- `POST /api/book/release` - Release locked seats
- `GET /api/bookings` - User's bookings (requires auth)

### Admin
- `POST /api/admin/movie` - Add/update movie
- `POST /api/admin/city` - Add/update city
- `POST /api/admin/cinema` - Add/update cinema
- `POST /api/admin/show` - Add/update show

## 🔧 Local Development

### Run Locally

```powershell
# Compile
javac SimpleAPI.java

# Run (default port 8080)
java SimpleAPI

# Or specify port
$env:PORT = "3000"; java SimpleAPI
```

### Test Locally with Docker

```powershell
# Build image
docker build -t bookmyshow-backend .

# Run container
docker run -p 8080:8080 bookmyshow-backend

# Test
curl http://localhost:8080/api/cities
```

## 🔄 Update Deployment

After making changes:

```powershell
git add .
git commit -m "Your update message"
git push origin main
```

Render will automatically detect the push and redeploy (2-3 minutes).

## 📊 Sample Data

The API includes pre-populated data:

### Users
- **Admin**: `admin` / `admin123`
- **Demo**: `demo` / `demo`

### Cities
Chennai, Coimbatore, Salem, Namakkal, Rasipuram, Pollachi

### Movies
Leo, Jailer, Ponniyin Selvan 2, Vikram, Varisu, Indian 2

## ⚙️ Environment Variables

Render automatically configures:
- `PORT` - Dynamic port assignment (required by Render)
- `JAVA_OPTS` - JVM memory settings: `-Xmx256m -Xms128m`

No additional configuration needed!

## 💡 Features

- ✅ Zero external dependencies (uses Java built-in HTTP server)
- ✅ In-memory data storage
- ✅ Session-based authentication
- ✅ Seat locking for concurrent bookings (5-minute lock)
- ✅ CORS enabled for frontend integration
- ✅ Admin endpoints for content management

## ⚠️ Important Notes

### Free Tier Limitations
- **Spin Down**: Service sleeps after 15 minutes of inactivity
- **Spin Up Time**: First request takes 30-50 seconds after sleep
- **Memory**: 512 MB RAM
- **Storage**: Ephemeral (data resets on redeploy)

### Keep Service Awake (Optional)
Use a cron service to ping every 10-14 minutes:
- [Cron-job.org](https://cron-job.org)
- [UptimeRobot](https://uptimerobot.com)

Ping URL: `https://your-app.onrender.com/api/cities`

### Data Persistence
Current implementation uses in-memory storage. Data is lost on:
- Service restart
- Redeployment
- Inactivity spin-down

For production, consider:
- MongoDB Atlas (free tier available)
- PostgreSQL on Render
- Redis for caching

## 🆘 Troubleshooting

### Build Fails
- Check Render logs in dashboard
- Verify Java syntax: `javac SimpleAPI.java` locally
- Ensure Dockerfile is correct

### Service Crashes
- Check memory usage (free tier: 512MB limit)
- Review Render logs for stack traces
- Test locally first with Docker

### Slow Response
- First request after spin-down takes 30-50s (normal for free tier)
- Subsequent requests are fast
- Consider keep-alive service if needed

### CORS Errors
- Already configured with `Access-Control-Allow-Origin: *`
- Check browser console for actual error
- Verify frontend uses correct backend URL

## 📚 Additional Documentation

For more detailed instructions, see the main project documentation:
- Full deployment guide with screenshots
- Frontend integration steps
- Production deployment checklist

## 💰 Cost

- **Render Free Tier**: $0/month
- No credit card required
- 750 hours/month (enough for 1 service 24/7)
- Automatic HTTPS included

## 🔗 Links

- [Render Dashboard](https://dashboard.render.com/)
- [Render Docs](https://render.com/docs)
- [GitHub Repository](https://github.com)

## 📧 Support

For issues:
1. Check Render build/runtime logs
2. Test locally with `java SimpleAPI.java`
3. Verify Docker build: `docker build -t test .`
4. Review Render community forum

---

**Ready to deploy? Follow Step 1 to push to GitHub!** 🚀
