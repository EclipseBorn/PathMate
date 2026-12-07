# 🧭 PathMate — Your Digital Campus Companion

<p align="center">
  <img src="https://img.shields.io/badge/React-20232A?style=for-the-badge&logo=react&logoColor=61DAFB" alt="React" />
  <img src="https://img.shields.io/badge/Tailwind_CSS-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white" alt="Tailwind CSS" />
  <img src="https://img.shields.io/badge/Java_21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL" />
  <img src="https://img.shields.io/badge/Google_Gemini-8E75B2?style=for-the-badge&logo=googlegemini&logoColor=white" alt="Google Gemini" />
</p>

**PathMate** is an AI-powered digital campus companion designed for freshers at **Saranathan College of Engineering (SCE)**. It brings campus navigation, academic resources, student communities, onboarding tools, and college information into one platform—helping students settle into campus life with greater confidence.

Instead of searching across multiple sources, students can use PathMate to navigate campus, discover opportunities, manage tasks, access learning resources, and get assistance through an AI-powered campus companion.

## ✨ Key Features

### 🗺️ Interactive Campus Navigation
- Explore campus using **satellite and 2D map views**.
- Discover buildings and campus locations through interactive markers.
- Navigate with walking routes and entrance selection.
- Track your position using GPS and recalculate routes when needed.

### 🤖 AI-Powered Campus Assistant
- Get assistance with college information and campus-related questions.
- Access academic guidance and student support through a conversational interface.
- Integrate the Gemini API with a database-first approach to prioritize available college information.

### 🎓 Academic Hub
- Access study materials and academic resources.
- Follow onboarding checklists to get started with college life.
- Organize tasks and keep track of important activities.

### 🤝 Student Community
- Discover clubs and campus events.
- Connect with senior mentors.
- Explore roommate discovery features.
- Find relevant hostel and transport information.

### 📢 Campus Updates
- Access official notices and important announcements.
- Stay informed about college activities and events.

### 🛠️ Admin Control Center
- Manage student information and campus content.
- Maintain notices, events, clubs, and campus locations.
- Handle student reviews and support tickets.
- Manage database-backed content through a centralized interface.

## 🧰 Tech Stack

| Technology | Purpose |
|---|---|
| React.js | Interactive frontend |
| Tailwind CSS | Responsive UI styling |
| Java 21 LTS | Backend runtime |
| Spring Boot 3.4 | Backend services, Spring Security, & REST APIs |
| PostgreSQL | Relational data storage |
| Firebase | Supporting application integration |
| Gemini API | AI-powered campus assistance |

## 🏗️ High-Level Architecture

```text
              STUDENT / ADMIN
                     |
                     v
             React.js Frontend
              + Tailwind CSS
                     |
                     v
             Spring Boot REST API
             (Java 21 + Spring Security)
                     |
             +-------+-------+
             |               |
             v               v
         PostgreSQL      Gemini API
         Campus Data     AI Assistance
             |
             v
      Managed Campus Content

        Firebase Integration
```

*Conceptual overview of the main technologies; exact service boundaries depend on the implementation.*

## 🎯 The Problem PathMate Solves

Starting college can be overwhelming. Freshers often need to find unfamiliar buildings, locate academic resources, understand campus procedures, discover student communities, and identify reliable sources of information.

PathMate brings these experiences together in one student-focused digital platform, combining campus navigation, academic support, community discovery, and administrative tools.

## 🚀 Getting Started

To run the project locally:

1. **Clone the repository**
   ```bash
   git clone https://github.com/EclipseBorn/PathMate.git
   cd PathMate
   ```

2. **Configure environment variables**  
   Set up the required database connection (`DATABASE_URL`), JWT secret, Gemini API key, and SMTP settings in `backend_java/.env` (see `backend_java/.env.example`). Keep secret keys out of source control.

3. **Start the Java Spring Boot backend (`backend_java/`)**
   ```bash
   cd backend_java
   ./mvnw spring-boot:run   # On Windows: .\mvnw.cmd spring-boot:run
   ```

4. **Install dependencies & start the frontend (`frontend/`)**
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

> **Note:** Exact directory names, environment variable names, and run commands should match the current repository implementation.

## 🔐 Security & Responsible Use

- Keep API keys and database credentials in environment variables.
- Restrict administrative functionality to authorized users.
- Handle student information and location data responsibly.
- Treat AI-generated responses as assistance, and verify important college information against reliable sources.

## 🌱 Project Vision

PathMate aims to make the transition into college life more accessible by connecting **navigation, knowledge, student communities, and campus services** in one digital companion.

## 👨‍💻 Developer

**Theoudar Doss D**

- GitHub: [EclipseBorn](https://github.com/EclipseBorn)
- LinkedIn: [Connect on LinkedIn](https://www.linkedin.com/in/theoudar/)

---

<p align="center">
  <strong>Find your way. Find your people. Make campus feel like home. 🧭</strong>
</p>
