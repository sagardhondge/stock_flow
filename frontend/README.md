# StockFlow frontend

The StockFlow web client is built with React, Vite, Bootstrap, and Axios. It connects to the Spring Boot API in the repository root.

## Run locally

1. Start the backend from the repository root. Its default API URL is `http://localhost:9093`.
2. Open a terminal in `frontend` and run `npm install` once.
3. Copy `.env.example` to `.env` if you need to change the API URL. Set `VITE_API_URL` to the backend origin, without `/api`.
4. Run `npm run dev` and open the local URL printed by Vite (normally `http://127.0.0.1:5173`).

## Screens

- Shop: browse and search the active catalog, filter by category, price and stock, sort and paginate results, and view the product gallery.
- Account: register, verify the development email token, sign in, and keep a session with access and refresh tokens.
- Customer: manage a cart, save a delivery address, place seller-split orders, track orders, and cancel eligible orders.
- Seller: create, edit and remove listings, set sale prices, upload up to five JPG/PNG/WebP images (5 MB each), manage stock, ship whole or partial orders, and review sales and inventory history.
- Admin: approve sellers, enable accounts, manage categories and subcategories, moderate listings, adjust stock, manage orders and refunds, and review sales.

Seller registration requires approval by an administrator. Creating the first admin remains a backend/database setup step.

Product images are stored locally by the backend in `uploads/products` by default. The backend database migration adds the image URL column; restart the backend after pulling the frontend/backend changes so Flyway can apply it.

## Source layout

- `src/App.jsx`: route table and role-protected routes.
- `src/pages/`: one component per screen: catalog, product details, login, registration, profile, cart, orders, seller dashboard, and admin dashboard.
- `src/components/`: shared site shell, reusable form/display components, and the protected-route guard.
- `src/api/`: Axios client, access-token handling, refresh, and API error helpers.
- `src/auth/`: session state and authentication actions.
- `src/styles.css`: shared responsive design.
