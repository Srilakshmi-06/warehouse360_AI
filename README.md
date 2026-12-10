
# 📦 Warehouse360 – Multi-Warehouse Management System

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-green)
![React](https://img.shields.io/badge/React-19-blue)
![MySQL](https://img.shields.io/badge/MySQL-Database-blue)
![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-4-38B2AC)

## 📖 Overview

Warehouse360 is a full-stack multi-warehouse management
system designed to centralize warehouse operations,
inventory tracking, product management, and stock transfers.

The platform provides an interactive dashboard to monitor
stock availability, warehouse performance, inventory value,
and product movements across multiple warehouse locations.

## ✨ Features

### 📊 Dashboard
- Centralized operational overview
- Warehouse and product statistics
- Inventory value monitoring
- Interactive data visualization
- Recent stock movement history

### 🏭 Warehouse Management
- Create, view, update, and manage warehouses
- Monitor warehouse information and status
- Manage multiple warehouse locations

### 📦 Product Management
- Add, update, and delete products
- Unique SKU-based product identification
- Product categorization
- Product pricing and status management
- Search and filter products

### 📋 Inventory Management
- Warehouse-specific inventory tracking
- Available and reserved stock monitoring
- Incoming stock management
- Inventory valuation
- Reorder-level configuration and updates

### 🚚 Stock Transfer Management
- Inter-warehouse stock transfer requests
- Transfer approval and rejection
- Dispatch and receipt tracking
- Transfer cancellation
- Transfer history monitoring

### 🔄 Stock Movement Tracking
- Track stock additions and removals
- Maintain inventory movement history
- Monitor warehouse-level stock transactions

### ⚠️ Low Stock Alerts
- Identify products below reorder levels
- Monitor insufficient inventory
- Support timely stock replenishment

## 🛠️ Technology Stack

| Layer | Technologies |
|-------|-------------|
| Frontend | React, Vite |
| Styling | Tailwind CSS |
| Backend | Java 17, Spring Boot |
| Database | MySQL |
| ORM | Spring Data JPA, Hibernate |
| API Communication | REST API, Axios |
| Visualization | Recharts |
| Icons | Lucide React |
| Notifications | React Hot Toast |
| Build Tool | Maven |
| Version Control | Git, GitHub |

## 🏗️ System Architecture

```mermaid
flowchart TD
    A[User] --> B[React Frontend]
    B --> C[Axios REST API]
    C --> D[Spring Boot Controllers]
    D --> E[Service Layer]
    E --> F[Repository Layer]
    F --> G[(MySQL Database)]
    D --> H[Global Exception Handler]
```

The application follows a layered architecture that separates
the presentation, business logic, and data access layers,
improving maintainability and scalability.

## 📂 Project Structure

```text
Warehouse360/
├── frontend/
│   ├── public/
│   ├── src/
│   │   ├── assets/
│   │   ├── components/
│   │   ├── layouts/
│   │   ├── pages/
│   │   ├── services/
│   │   ├── App.jsx
│   │   └── index.css
│   ├── .env.example
│   └── package.json
│
├── warehouse360/
│   ├── src/main/
│   │   ├── java/com/example/warehouse360/
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── dto/
│   │   │   ├── entity/
│   │   │   ├── enums/
│   │   │   ├── exception/
│   │   │   ├── repository/
│   │   │   └── service/
│   │   └── resources/
│   ├── .env.example
│   └── pom.xml
│
└── README.md
```

## 🔌 API Modules

| Endpoint | Description |
|----------|-------------|
| `/api/warehouses` | Warehouse management |
| `/api/products` | Product management |
| `/api/inventory` | Inventory management |
| `/api/stock-movements` | Stock movement history |
| `/api/transfers` | Stock transfer management |
| `/api/inventory/low-stock` | Low stock monitoring |
| `/api/inventory/total-value` | Inventory valuation |

## 🔄 Stock Transfer Workflow

```mermaid
flowchart LR
    A[Requested] --> B[Approved]
    A --> C[Rejected]
    A --> D[Cancelled]
    B --> D
    B --> E[Dispatched]
    E --> F[Received]
```

The workflow supports controlled stock movement between
warehouses through multiple transfer lifecycle stages.

## 🚀 Getting Started

### Prerequisites

- Java JDK 17 or compatible newer version
- Node.js 22.12+ (Node 24 LTS also works)
- npm
- MySQL Server
- Git if cloning the repository

### 1. Open the Project

Extract the ZIP and open its `Warehouse360` folder, or clone the repository:

```bash
git clone https://github.com/Srilakshmi-06/Warehouse360.git
cd Warehouse360
```

### 2. Create MySQL Database

```sql
CREATE DATABASE warehouse360;
```

### 3. Configure Backend

```powershell
cd warehouse360
Copy-Item .env.example .env
```

Update the `.env` file with your MySQL credentials:

```env
DB_URL=jdbc:mysql://localhost:3306/warehouse360
DB_USERNAME=your_username
DB_PASSWORD=your_password
SERVER_PORT=8082
```

### 4. Create an Administrator and Start the Backend

In the `warehouse360` folder, set the first administrator's email and password in your PowerShell session:

```powershell
$env:WAREHOUSE360_ADMIN_EMAIL = Read-Host 'Administrator email'
$adminSecret = Read-Host 'Administrator password (minimum 12 characters)' -AsSecureString
$env:WAREHOUSE360_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', $adminSecret).Password
try {
    .\mvnw.cmd spring-boot:run
} finally {
    Remove-Item Env:WAREHOUSE360_ADMIN_PASSWORD, Env:WAREHOUSE360_ADMIN_EMAIL -ErrorAction SilentlyContinue
    $adminSecret.Dispose()
}
```

Spring Boot creates the administrator if the chosen email is new. Pick an email that has never been used for staff signup. The account and password hash stay in MySQL. You can start the backend normally on later runs. The bootstrap settings never change an existing account's password or role.

#### Normal backend startup

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux or macOS:

```bash
chmod +x mvnw
./mvnw spring-boot:run
```

Backend URL:

http://localhost:8082

### 5. Start the Frontend

In a second terminal, from the project root:

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

Open [http://localhost:5173](http://localhost:5173) and sign in as the administrator you created. The signup page creates warehouse staff accounts. Vite compiles the Tailwind CSS and proxies `/api` to the backend on port 8082. To use a different backend port, copy `.env.example` to `.env` and set `WAREHOUSE360_API_TARGET`. Restart Vite after editing `.env`.

Use `npm run build` to generate the frontend in `frontend/dist`. For deployment, serve the frontend and API through the same HTTPS origin. Route `/api` to Spring Boot, serve `index.html` for frontend routes, and set `WAREHOUSE360_SECURE_COOKIE=true`. Set `WAREHOUSE360_FRONTEND_ORIGIN` to the frontend origin if your proxy forwards a different Host header. Self-service signup gives staff access across all warehouses, so use a trusted workspace network.

### 6. Try the Warehouse Workflow

1. Create two active warehouses and one active product.
2. Open Inventory and add the product to the source warehouse with opening stock. Try Stock in, Stock out and Reorder level.
3. Request a transfer, then approve it to reserve source units and record incoming units at the destination.
4. Dispatch and receive the transfer. Check Inventory, Stock movements, Low stock alerts and the dashboard for the updated balances.

## 🗃️ Database Entities

| Entity | Purpose |
|--------|---------|
| Warehouse | Warehouse information |
| Product | Product details and SKU |
| Inventory | Warehouse-specific stock records |
| StockMovement | Inventory transaction history |
| StockTransfer | Inter-warehouse transfer records |

## Document Assistant (RAG)

The assistant follows the [ShopEasy Colab notebook](https://colab.research.google.com/drive/1XAs_mPJ4uA6xUUnHYBH24J7ZrrGIt5ru) workflow. It extracts text from searchable PDFs, splits each page into overlapping passages, embeds the passages, and retrieves the three closest matches. Gemini generates an answer from those matches. Warehouse360 validates the citation numbers and displays the PDF names and page numbers. Both signed-in roles can use the assistant. Its source is the document collection, so use the Inventory page for current stock counts.

1. In the backend folder (`warehouse360`), create `rag-documents` and add searchable PDFs, such as warehouse procedures and training manuals. Scanned PDFs need a text layer. Use up to 30 PDFs, 15 MB and 200 pages per file, and 1,200 indexed passages in total.
2. Set `GEMINI_API_KEY` in your backend `.env` or PowerShell environment. Leave it out of frontend settings. The assistant sends document text and questions to the Gemini API. Use PDFs you are authorized to share with that service and with both Warehouse360 roles.
3. Start Spring Boot as usual and open **Document Assistant** after signing in. The first successful request builds the index in memory. Restart Spring Boot after adding, replacing, or removing PDFs. The rest of the app works without Gemini configuration.

The defaults are `gemini-embedding-001` and `gemini-3.5-flash-lite`, matching the notebook. Override them with `WAREHOUSE360_RAG_EMBEDDING_MODEL` and `WAREHOUSE360_RAG_ANSWER_MODEL` if your Gemini project uses different compatible models. You can also override the PDF folder with `WAREHOUSE360_RAG_DIRECTORY`.

## 🔐 Accounts and Permissions

| Action | Administrator | Warehouse staff |
|---|---|---|
| View dashboard, warehouses, products, inventory, histories and alerts | Yes | Yes |
| Record stock in and stock out | Yes | Yes |
| Request, dispatch and receive stock transfers | Yes | Yes |
| Create, edit or delete warehouses and products | Yes | |
| Open inventory records and edit reorder levels | Yes | |
| Approve, reject or cancel stock transfers | Yes | |

Spring Security enforces permissions on the API. The browser uses an HTTP-only session cookie, and write requests include a CSRF token. Passwords are stored as BCrypt hashes. Staff signup accepts an email and a password of at least 12 characters and up to 72 UTF-8 bytes.

## Configuration and Error Handling

- Environment-based database configuration
- Sensitive configuration excluded using .gitignore
- Data Transfer Objects (DTOs)
- Request validation
- Global exception handling
- Custom business logic exceptions
- Layered backend architecture

## 🔮 Future Enhancements

- Supplier management
- Purchase order management
- Barcode and QR code integration
- Advanced reports and analytics
- Automated stock replenishment
- AI-based inventory demand forecasting
- Docker containerization
- Cloud deployment

## 👩‍💻 Author

**Sri Lakshmi G**

B.Tech – Computer Science and Business Systems

- GitHub: [Srilakshmi-06](https://github.com/Srilakshmi-06)
- LinkedIn: [Sri Lakshmi G](https://www.linkedin.com/in/sri-lakshmi-g-2b128b330/)

---

⭐ If you find this project useful, consider starring
the repository.

**Warehouse360 – Smarter Inventory. Seamless Operations.**
