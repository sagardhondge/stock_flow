# StockFlow

StockFlow is a local e-commerce and inventory application built with Spring Boot, Java 21, MySQL and React. Customers buy products from approved sellers. Each seller fulfills their own orders, and administrators manage the marketplace.

## Run locally

1. Start MySQL on port 3306. Configure the database connection in your local `src/main/resources/application-dev.properties` or with `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`. Use a MySQL database dedicated to StockFlow.
2. Configure `STOCKFLOW_JWT_SECRET` with at least 32 random bytes. Configure the Brevo SMTP credentials for verification and password recovery as described in [Learning flows](LEARNING_FEATURES.md).
3. In the repository root run `.\mvnw.cmd spring-boot:run`. Flyway applies the migrations on startup. The backend listens on port 9093.
4. In a second terminal, open `frontend`, run `npm ci` on the first run, then `npm run dev`. Open the URL Vite prints.

## What to try

| Account | Workflow |
| --- | --- |
| Customer | Search the catalog, choose a quantity, use Add to bag or Order now, choose card or UPI, resume payment, and track each shipment. Open the gear for account settings and Alerts for notifications. |
| Seller | Create a seller account and have an admin approve it. Manage listings, photos, sale prices and stock. Confirm a paid order, start processing, ship some or all units, and mark it delivered. |
| Admin | Approve sellers, manage categories, and use Sales and operations to manage accounts, listings, stock, orders and refunds. Revenue counts orders currently marked paid. Daily sales group them by the date the order was placed. |

An admin can delete a category from **Current categories**. Its products move to **General**, and its subcategories become top-level categories. StockFlow creates General on the first deletion and protects it from editing and deletion. Sellers can use **Move category** for one listing or select **Move all my listings** for the whole source category.

The first local administrator can register and verify an ordinary account, then the database owner can grant that existing account the admin role. Substitute the intended email and sign in again after the grant.

```sql
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'ROLE_ADMIN'
WHERE u.email = 'your-admin@example.test'
  AND NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id=u.id AND ur.role_id=r.id);
```

Payment is simulated locally. Only the method and simulated outcome are sent to the server. For email configuration, verification, and payment examples, see [Learning flows](LEARNING_FEATURES.md). The [frontend guide](frontend/README.md) describes the screens and Vite configuration.

## Local checks

Run `.\mvnw.cmd test` in the project root and `npm run build` in `frontend`. The backend tests use the configured MySQL credentials on localhost port 3306 and require permission to create a uniquely named `stockflow_it_*` schema. They migrate and use that schema, then remove it. Test fixtures and orders are isolated from your application data.
