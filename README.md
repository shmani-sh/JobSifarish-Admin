# 🛡️ JobSifarish-Admin — Dedicated Governance & Moderation Microservice

> **Architecture:** Standalone Spring Boot 3.3.4 (Java 21) Microservice  
> **Default Port:** 8083  
> **Database:** Shared PostgreSQL (JobSifarishDev / production)  
> **API Gateway:** Nginx Reverse Proxy routing /api/admin/** -> Port 8083

---

## 📌 Overview
JobSifarish-Admin is the dedicated administrative, governance, trust & safety, and financial operations engine for the **JobSifarish** platform. Separated from the public-facing candidate/recruiter monolith, it ensures:
1. **Zero Attack Surface on Public Gateway**: /api/admin/** routes are isolated from public traffic and can be locked down behind IP whitelists or VPNs.
2. **Independent Deployments**: Admin fixes and reporting features can be released without restarting or risking candidate/mentor live sessions.
3. **Dedicated Performance**: Heavy analytical queries and report generations run on their own JVM without impacting user-facing latency.

---

## 🚀 Port & Routing Configuration
- **Core User Application:** Runs on Port 8080 (or 8082)
- **Admin Microservice:** Runs on Port 8083
- **Swagger / OpenAPI Documentation:** http://localhost:8083/swagger-ui.html

---

## 🛠️ Build & Run Commands

### 1. Build Executable JAR
`ash
mvn clean package -DskipTests
`
*Produces 	arget/jobsifarish-admin.jar.*

### 2. Run Locally
`ash
java -jar target/jobsifarish-admin.jar
`

---

## 🌐 Nginx Traffic Routing (API Gateway Integration)
To route admin traffic on your production Linux server, add this block to /etc/nginx/sites-available/jobsifarish:

`
ginx
# Route all admin requests to the dedicated Admin Microservice
location /api/admin/ {
    proxy_pass http://127.0.0.1:8083;
    proxy_set_header Host System.Management.Automation.Internal.Host.InternalHost;
    proxy_set_header X-Real-IP ;
    proxy_set_header X-Forwarded-For ;
    proxy_set_header X-Forwarded-Proto ;
}
`

---

## 📚 Core Admin Subsystems
- **User Governance:** /api/admin/platform-users/**
- **Mentor Verification:** /api/admin/mentor/verifications/**
- **Financials & Escrow:** /api/admin/payment/**
- **Disputes & Reports:** /api/admin/reports/**
