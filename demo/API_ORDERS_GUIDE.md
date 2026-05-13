# API Orders Endpoints Guide

## Purpose
The `/api/orders` endpoints allow **authenticated customers** to view and manage their **purchase history** (previous orders).

All endpoints require:
- **Authentication**: Valid JWT token (customer role)
- **Ownership**: Can only view/manage own orders

---

## Endpoints

### 1. `GET /api/orders`
**Purpose**: List all orders for the authenticated customer

**Response**: Array of customer's orders with details
```json
[
  {
    "id": 1,
    "orderNumber": "ORD-001",
    "orderStatus": "COMPLETED",
    "totalAmount": 2500.00,
    "placedAt": "2026-04-28T10:30:00",
    "customerId": 5
  },
  {
    "id": 2,
    "orderNumber": "ORD-002",
    "orderStatus": "PENDING",
    "totalAmount": 1500.00,
    "placedAt": "2026-04-28T14:15:00",
    "customerId": 5
  }
]
```

**Use**: Browse all previous purchases

---

### 2. `GET /api/orders/{id}`
**Purpose**: Get details of a single order by ID (scoped to logged-in customer)

**Example**: `GET /api/orders/1`

**Response**:
```json
{
  "id": 1,
  "orderNumber": "ORD-001",
  "orderStatus": "COMPLETED",
  "totalAmount": 2500.00,
  "placedAt": "2026-04-28T10:30:00",
  "customerId": 5
}
```

**Use**: View specific order details

---

### 3. `GET /api/orders/{orderId}/items`
**Purpose**: List all items (products) in a specific order

**Example**: `GET /api/orders/1/items`

**Response**: Array of items in the order
```json
[
  {
    "id": 101,
    "productId": 10,
    "productName": "Laptop",
    "quantity": 1,
    "pricePerUnit": 2500.00,
    "orderId": 1
  },
  {
    "id": 102,
    "productId": 15,
    "productName": "Mouse",
    "quantity": 2,
    "pricePerUnit": 500.00,
    "orderId": 1
  }
]
```

**Use**: See what products were purchased in an order

---

### 4. `GET /api/orders/{orderId}/payment`
**Purpose**: Get payment details for an order

**Example**: `GET /api/orders/1/payment`

**Response**:
```json
{
  "id": 201,
  "paymentMethod": "RAZORPAY",
  "paymentStatus": "SUCCESS",
  "amount": 2500.00,
  "paidAt": "2026-04-28T10:35:00",
  "orderId": 1
}
```

**Use**: View payment status and method used for the order

---

### 5. `GET /api/orders/{orderId}/shipment`
**Purpose**: Get shipment/delivery tracking info for an order

**Example**: `GET /api/orders/1/shipment`

**Response**:
```json
{
  "id": 301,
  "carrierName": "FedEx",
  "trackingNumber": "FDX123456789",
  "shipmentStatus": "DELIVERED",
  "shippedAt": "2026-04-28T11:00:00",
  "deliveredAt": "2026-04-29T15:30:00",
  "orderId": 1
}
```

**Use**: Track where the order is and when it will arrive

---

### 6. `GET /api/orders/{orderId}/invoice`
**Purpose**: Get the invoice/receipt for an order

**Example**: `GET /api/orders/1/invoice`

**Response**:
```json
{
  "id": 401,
  "invoiceNumber": "INV-2026-001",
  "totalAmount": 2500.00,
  "issuedAt": "2026-04-28T10:40:00",
  "orderId": 1
}
```

**Use**: Download or view receipt/invoice

---

## Testing Flow

### With Auth Enabled (`ENABLE_AUTH=true`)
1. **Register** → `POST /register/customer`
2. **Login** → `POST /login` (get JWT token)
3. **List orders** → `GET /api/orders` (include token in header)
4. **View order details** → `GET /api/orders/{id}`
5. **View items** → `GET /api/orders/{id}/items`
6. **View payment** → `GET /api/orders/{id}/payment`
7. **View shipment** → `GET /api/orders/{id}/shipment`
8. **View invoice** → `GET /api/orders/{id}/invoice`

### With Auth Disabled (`ENABLE_AUTH=false`)
- All endpoints above are accessible **without** a token
- Useful for OWASP ZAP testing to crawl the entire order structure

---

## Key Points

✅ **Ownership Scoped**: Customers can only see their own orders
✅ **Protected**: Requires JWT authentication (unless disabled)
✅ **Nested**: Items, payment, shipment, invoice are nested under order
✅ **Read-only**: These are GET endpoints (view only, no modifications)
✅ **Purchase History**: Shows all previous customer purchases

---

## Error Responses

| Status | Scenario |
|--------|----------|
| `401` | No valid JWT token provided |
| `403` | Trying to access another customer's order |
| `404` | Order ID does not exist or doesn't belong to customer |

---

## Example cURL Commands

### List all orders
```bash
curl -H "Authorization: Bearer <token>" http://localhost:8080/api/orders
```

### Get specific order
```bash
curl -H "Authorization: Bearer <token>" http://localhost:8080/api/orders/1
```

### View order items
```bash
curl -H "Authorization: Bearer <token>" http://localhost:8080/api/orders/1/items
```

### View payment status
```bash
curl -H "Authorization: Bearer <token>" http://localhost:8080/api/orders/1/payment
```

### View shipment tracking
```bash
curl -H "Authorization: Bearer <token>" http://localhost:8080/api/orders/1/shipment
```

### View invoice
```bash
curl -H "Authorization: Bearer <token>" http://localhost:8080/api/orders/1/invoice
```

---

## Database Requirement

For testing to work, you need:
- ✅ At least 1 customer registered
- ✅ At least 1 order for that customer
- ✅ Items linked to the order
- ✅ Payment record for the order
- ✅ Shipment record for the order
- ✅ Invoice record for the order

If you get **404 not found**, check if the order exists in the database first.
