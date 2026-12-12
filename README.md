
# 📦 Warehouse360 – Multi-Warehouse Management System

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-green)
![React](https://img.shields.io/badge/React-19-blue)
![MySQL](https://img.shields.io/badge/MySQL-Database-blue)
![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-4-38B2AC)

New to the project? Start with [Getting started](#getting-started) to run Warehouse360 locally.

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
| `/api/bulk-import` | Admin-only CSV templates, validation, and confirmed imports |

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

## Getting started

Run MySQL first, then start the Spring Boot backend and the React frontend in separate terminals. The commands below use Windows PowerShell.

### Prerequisites

- Java JDK 17 or a compatible newer JDK. Check with `java -version`.
- Node.js 22.12+ (Node 24 LTS also works)
- npm, included with Node.js. Check with `node -v` and `npm.cmd -v`.
- MySQL Server running locally on port 3306, with a MySQL account you can connect with
- Git if cloning the repository

### 1. Open the Project

Extract the ZIP, then open the project directory containing both `frontend` and `warehouse360`. If you're using Git, clone the project first.

```powershell
git clone https://github.com/Srilakshmi-06/warehouse360_AI.git
Set-Location warehouse360_AI
```

### 2. Create the MySQL database

Connect to MySQL using MySQL Workbench or the `mysql` client. Run this SQL once.

```sql
CREATE DATABASE IF NOT EXISTS warehouse360 CHARACTER SET utf8mb4;
```

Use a MySQL account that can read and write to `warehouse360` and create or alter its tables. On startup, Hibernate creates the application tables, including chat history, using the existing `ddl-auto=update` setting. A fresh database starts with an empty warehouse catalog.

### 3. Configure Backend

```powershell
cd warehouse360
Copy-Item .env.example .env
```

Open `warehouse360/.env` and replace `your_username` and `your_password` with your MySQL account credentials.

```env
DB_URL=jdbc:mysql://localhost:3306/warehouse360
DB_USERNAME=your_username
DB_PASSWORD=your_password
SERVER_PORT=8082
```

To enable the assistant, add `GEMINI_API_KEY=your_gemini_api_key` to that same backend file and replace the placeholder with your own Gemini API key. The warehouse screens work without a Gemini key. Keep `.env` local and use `.env.example` when sharing configuration.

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

Spring Boot creates the administrator if the chosen email is new. Pick an email that has never been used for staff signup. This is the account you will use on the Warehouse360 sign-in screen. Keep the backend terminal open and wait for the log to show that Warehouse360 has started. On later runs, use the normal startup command.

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

On Linux or macOS, run `npm ci` and `npm run dev` from the `frontend` directory.

Keep the frontend terminal open. Open [http://localhost:5173](http://localhost:5173) and sign in as the administrator you created. Use **Sign up** to create a warehouse staff account. Vite proxies `/api` to Spring Boot on port 8082.

If the backend fails to start, check that MySQL is running and that `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` in `warehouse360/.env` match your local setup. If the frontend loads but sign-in returns `502 Bad Gateway`, check that Spring Boot has finished starting. If you changed the backend port, set `WAREHOUSE360_API_TARGET` in `frontend/.env` to that URL and restart Vite.

Use `npm run build` to generate the frontend in `frontend/dist`. For deployment, serve the frontend and API through the same HTTPS origin. Route `/api` to Spring Boot, serve `index.html` for frontend routes, and set `WAREHOUSE360_SECURE_COOKIE=true`. Set `WAREHOUSE360_FRONTEND_ORIGIN` to the frontend origin if your proxy forwards a different Host header. Self-service signup gives staff access across all warehouses, so use a trusted workspace network.

### 6. Try the Warehouse Workflow

1. Create two active warehouses and one active product.
2. Open Inventory and add the product to the source warehouse with opening stock. Try Stock in, Stock out and Reorder level.
3. Request a transfer, then approve it to reserve source units and record incoming units at the destination.
4. Dispatch and receive the transfer. Check Inventory, Stock movements, Low stock alerts and the dashboard for the updated balances.

## Bulk import

Sign in as an administrator and choose **Bulk Import** from the dashboard. Download the template for each import type, replace its sample rows in Excel, and save as **CSV UTF-8 (Comma delimited)**. Keep the template header names. Limits are 1 MB and 2,000 data rows per file.

1. Import **Warehouses** and **Products** first. Existing warehouse codes and SKUs, and repeated valid keys in the same file, are skipped. Catalog imports add records only.
2. Import **New inventory** using warehouse code and product SKU from those catalogs. Existing warehouse/SKU pairs are skipped. A blank opening quantity defaults to zero and a blank reorder level defaults to 10. Positive opening quantities appear in Stock Movements as **Stock In**.
3. Use **Stock adjustments** for existing inventory. Enter a positive quantity to add stock or a negative quantity to remove it. Include each warehouse/SKU pair once per adjustments file. The preview shows the current on-hand quantity, the change, and the expected result.
4. Choose **Validate CSV** before confirming. If any row is invalid, download the error CSV, correct the listed rows and columns, and upload a new file. Validation only saves the preview. Confirmation is available for 30 minutes.
5. Choose **Confirm import** on a clean preview. Keep the page open to process batches and see the applied, skipped, and failed counts. If interrupted, reopen the same import URL and choose **Resume import**. Completed rows cannot be applied twice by resending a confirmation or batch.

Rows commit individually. If warehouse data changes after validation, the server rechecks the affected row and continues with other valid rows. Failed rows leave no partial changes and appear in the downloadable errors. Review the final summary before correcting and reimporting failed rows. Import jobs and progress use the `bulk_import_jobs` table, which Hibernate creates on startup.

## 🗃️ Database Entities

| Entity | Purpose |
|--------|---------|
| Warehouse | Warehouse information |
| Product | Product details and SKU |
| Inventory | Warehouse-specific stock records |
| StockMovement | Inventory transaction history |
| StockTransfer | Inter-warehouse transfer records |

## AI Warehouse Assistant

After completing [Getting started](#getting-started) with a Gemini key, sign in and open **AI Warehouse Assistant**. Choose **New chat** to ask a question or select a saved conversation in **Chat history** to continue it. The three-dot menu next to a chat lets you rename or delete it.

The repository includes three searchable PDF guides in `warehouse360/rag-documents`. They cover receiving and dispatch, transfers and approvals, and low-stock replenishment. Add your own searchable PDFs to that directory to expand coverage. Scans need a text layer. Document search builds the index on first use. Restart Spring Boot after changing the PDFs. The limits are 30 PDFs, 15 MB and 200 pages per file, and 1,200 indexed passages total. Gemini receives the conversation context and the tool data relevant to the request. Set `WAREHOUSE360_RAG_DIRECTORY`, `WAREHOUSE360_RAG_EMBEDDING_MODEL`, or `WAREHOUSE360_RAG_ANSWER_MODEL` to override the defaults.

### How the Java agent works

1. Spring loads up to 16 recent messages from the signed-in user's chat and sends them with the new question and tool descriptions.
2. Gemini chooses a tool. Java checks the tool name and validates the arguments against the typed record. For example, a stock-out requires an inventory ID and a positive whole number.
3. The tool reads current data from the same services used by the warehouse screens or retrieves relevant PDF passages. Gemini can combine both results in one answer. PDF citations link to the source page.
4. For a proposed change, React shows the exact action and a **Confirm** button. The server verifies the five-minute confirmation, rechecks the role, and runs the existing business service in the same database transaction that consumes the confirmation. **STAFF** can move stock and request transfers. Transfer approval and reorder changes require **ADMIN**.
5. MySQL saves the conversation, messages, timestamps, and citations. Reopen a conversation after a refresh or use **New Chat** to start with empty context.

### Try it

- Ask “Compare Dell laptop availability in Chennai and Coimbatore. Show a bar chart and give me a CSV.”
- Follow with “Only show Electronics and download that as CSV.” Then ask “Download that as CSV” to reuse the latest snapshot.
- Ask “Show stock movements for the last 30 days as a line chart.” Ask what changed over a date range to get the supporting movement and transfer records.
- Ask “Which items in Coimbatore are below reorder level, and where can I move stock from?”
- Ask “Prepare a transfer of 20 Dell laptops from Chennai to Coimbatore. Use replenishment as the reason.” Check the product, warehouses, and units in the preview, then choose **Cancel** or **Confirm**. Approval, dispatch, and receipt remain separate steps.
- Ask “How many Dell laptops are available in Chennai?” then “What about Coimbatore?” Use catalog and warehouse names from your database if these records differ.
- Refresh, reopen the chat, and ask “What is its reorder level?” In a new chat, ask “What about Coimbatore?” to check that the assistant asks which product you mean.
- Ask “What should I check before dispatching a transfer?” or “Which products are low in Chennai and what is the replenishment procedure?”
- Ask to stock in two Dell laptops at Chennai. Review the preview before confirming. Use test inventory for action checks.

### Reports and downloads

The assistant can report stock by warehouse, low-stock items, inventory value by warehouse or category, movements by day, transfer counts by status, and replenishment options. Each report shows its filters, data timestamp, units, and a table preview. Comparison and trend reports include interactive charts with **Download PNG**. **Download CSV** exports the original authorized snapshot as UTF-8 with a header row, including up to 10,000 rows. Narrow the filters if the result exceeds that limit. The table previews the first 12 rows and charts display at most 366 data points. Dated reports support up to 366 calendar days and use the server's local dates.

**Save filter** stores the report criteria for your account. Select it from **Saved report filters** to generate a new snapshot in the current conversation. Explicit start and end dates remain fixed. Earlier snapshots and their downloads remain available in the saved conversation.

Hibernate adds a nullable `reports_json` column to `assistant_messages` and creates `assistant_saved_report_filters` on startup. Existing conversations need no backfill. If schema updates are managed externally in your deployment, apply those additions before running the upgraded backend.

Run the Java tests from `warehouse360` with `.\mvnw.cmd test`. The Spring context test needs MySQL and the assistant tests mock Gemini. Use `npm.cmd run build` and `npm.cmd run lint` from `frontend` to check the React app.

The default tests cover report calculations, CSV escaping, report and chat ownership, Gemini tool selection and snapshot reuse with mocked replies, and transfer confirmation, cancellation, staff permissions, and repeat confirmations with rollback-only MySQL fixtures. The opt-in suite below uses the real Gemini API for report and follow-up prompts and cancels its transfer preview.

To run the separate live Gemini checks, configure the backend key, keep the bundled PDF guides in the document directory, and add a Dell laptop product and Chennai and Coimbatore warehouses. These checks create and clean up temporary chats and only read inventory.

```powershell
$env:WAREHOUSE360_RUN_LIVE_TEST = 'true'
try {
    .\mvnw.cmd '-Dtest=WarehouseAssistantLiveTest' test
} finally {
    Remove-Item Env:WAREHOUSE360_RUN_LIVE_TEST
}
```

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
