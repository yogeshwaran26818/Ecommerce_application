# Razorpay Payment Gateway Integration - Complete Setup

## ✅ Implementation Complete

Your application now has full Razorpay integration for cart payments. Here's what has been implemented:

---

## Backend Components

### 1. **Configuration**
- **File**: [demo/src/main/resources/application.properties](demo/src/main/resources/application.properties)
- Added Razorpay credentials:
  ```properties
  razorpay.key.id=rzp_test_SgAxJUl8XeHv9H
  razorpay.key.secret=L1R2um42FdQUN9O0eA39Ruer
  ```

### 2. **RazorpayConfig.java**
- **Location**: [demo/src/main/java/com/example/demo/config/RazorpayConfig.java](demo/src/main/java/com/example/demo/config/RazorpayConfig.java)
- Provides RazorpayClient bean for API interactions

### 3. **RazorpayPayment Entity**
- **Location**: [demo/src/main/java/com/example/demo/model/RazorpayPayment.java](demo/src/main/java/com/example/demo/model/RazorpayPayment.java)
- Database table: `razorpay_payment`
- Fields:
  - razorpay_order_id (unique)
  - razorpay_payment_id_external
  - razorpay_signature
  - customer_id (FK)
  - cart_id (FK)
  - amount
  - status (CREATED/SUCCESS/FAILED)
  - created_at, updated_at

### 4. **RazorpayPaymentRepository**
- **Location**: [demo/src/main/java/com/example/demo/repository/RazorpayPaymentRepository.java](demo/src/main/java/com/example/demo/repository/RazorpayPaymentRepository.java)
- Methods:
  - `findByRazorpayOrderId(String)` - Find payment by Razorpay order ID
  - `findByRazorpayPaymentIdExternal(String)` - Find payment by payment ID

### 5. **PaymentService**
- **Location**: [demo/src/main/java/com/example/demo/service/PaymentService.java](demo/src/main/java/com/example/demo/service/PaymentService.java)
- Key Methods:

#### `createOrder(Long cartId, Long customerId)`
- Validates cart and customer
- Calculates total from cart items
- Creates Razorpay order via API
- Saves payment record with status=CREATED
- Returns: `{orderId, amount (in INR), currency}`

#### `verifyPayment(String razorpayOrderId, String razorpayPaymentId, String razorpaySignature)`
- Verifies HMAC SHA256 signature
- If valid:
  - Updates payment status to SUCCESS
  - **Reduces product stock** by ordered quantity
  - Clears the cart
  - Returns success response
- If invalid:
  - Updates payment status to FAILED
  - Throws error (stock NOT reduced)

### 6. **PaymentController**
- **Location**: [demo/src/main/java/com/example/demo/controller/PaymentController.java](demo/src/main/java/com/example/demo/controller/PaymentController.java)
- **Base URL**: `/api/payments`

#### Endpoints:

**POST /api/payments/razorpay/create-order**
```json
Request: { "cartId": 123 }
Response: {
  "orderId": "order_1234...",
  "amount": 5000,        // In INR
  "currency": "INR"
}
```

**POST /api/payments/razorpay/verify**
```json
Request: {
  "razorpayOrderId": "order_1234...",
  "razorpayPaymentId": "pay_1234...",
  "razorpaySignature": "9ef4dffbfd84f1..."
}
Response: {
  "success": true,
  "message": "Payment verified successfully"
}
```

---

## Frontend Components

### 1. **Razorpay Library**
- Added to [demo/frontend/index.html](demo/frontend/index.html):
  ```html
  <script src="https://checkout.razorpay.com/v1/checkout.js"></script>
  ```

### 2. **Payment Handler Function**
- **File**: [demo/frontend/src/App.jsx](demo/frontend/src/App.jsx)
- Function: `handleInitiatePayment()`

#### Flow:
1. Gets cart ID and customer ID
2. Calls `/api/payments/razorpay/create-order` to create order
3. Opens Razorpay checkout popup with:
   - Amount (in paise = amount × 100)
   - Currency (INR)
   - Order ID
   - Customer email
4. On success:
   - Calls `/api/payments/razorpay/verify` to verify signature
   - Clears cart display
   - Shows success message
   - Redirects to products page
5. On failure:
   - Shows error message
   - Cart remains intact for retry

### 3. **Cart UI Updates**
- **File**: [demo/frontend/src/App.jsx](demo/frontend/src/App.jsx) (lines ~1100-1160)

#### New Features:
- **Cart Item Subtotal**: Shows item quantity × unit price
- **Cart Total Section**: 
  - Displays total cart amount
  - "Proceed to Pay" button
  - Button disabled when cart is empty or processing
- Button styling with gradient (emerald to cyan)

---

## Database Schema

Run migrations or let Hibernate create these tables automatically:

```sql
CREATE TABLE razorpay_payment (
  razorpay_payment_id BIGINT PRIMARY KEY AUTO_INCREMENT,
  razorpay_order_id VARCHAR(50) NOT NULL UNIQUE,
  razorpay_payment_id_external VARCHAR(50),
  razorpay_signature VARCHAR(255),
  customer_id BIGINT NOT NULL,
  cart_id BIGINT NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  status VARCHAR(20) NOT NULL,
  created_at TIMESTAMP NOT NULL,
  updated_at TIMESTAMP,
  FOREIGN KEY (customer_id) REFERENCES customer(customer_id),
  FOREIGN KEY (cart_id) REFERENCES cart(cart_id)
);
```

---

## Security Features

1. **HMAC SHA256 Signature Verification**: Payment verified using key secret
2. **Transaction Safety**: Stock reduction only after payment verification
3. **Cart Isolation**: Customers can only access their own carts
4. **Authentication Required**: All payment endpoints require CUSTOMER role

---

## Dependencies Added

[demo/pom.xml](demo/pom.xml):
```xml
<dependency>
  <groupId>com.razorpay</groupId>
  <artifactId>razorpay-java</artifactId>
  <version>1.4.5</version>
</dependency>
```

---

## How to Test

### Using Razorpay Test Credentials:

1. **Log in as Customer**: Use your customer credentials
2. **Add Products to Cart**: Add items to your cart
3. **View Cart**: Navigate to `/customer/{customerId}/cart`
4. **Click "Proceed to Pay"**:
   - Razorpay popup opens
   - Use test card: `4111 1111 1111 1111`
   - Any future expiry date
   - Any CVV (e.g., 123)
5. **Payment Success**:
   - Cart clears automatically
   - Product stock reduces by ordered quantity
   - Redirects to products page

### Test Credentials:
- **Key ID**: `rzp_test_SgAxJUl8XeHv9H`
- **Key Secret**: `L1R2um42FdQUN9O0eA39Ruer`
- **Test Card**: `4111 1111 1111 1111`

---

## Business Logic

### Stock Management:
- ✅ Stock reduced ONLY after payment verification
- ✅ If signature invalid: stock NOT changed
- ✅ If payment fails: cart remains for retry

### Cart Clearing:
- ✅ Cart emptied immediately after successful verification
- ✅ Prevents duplicate orders

### Payment Status Tracking:
- `CREATED` - Razorpay order created, awaiting payment
- `SUCCESS` - Payment verified, stock reduced, cart cleared
- `FAILED` - Signature verification failed, no stock reduction

---

## Environment Variables (Optional)

You can override defaults by setting:
```bash
export RAZORPAY_KEY_ID="your_live_key_id"
export RAZORPAY_KEY_SECRET="your_live_key_secret"
```

---

## What's Next?

1. **Order Creation**: After payment success, create Order and OrderItem records
2. **Email Notifications**: Send confirmation email to customer
3. **Payment Status Page**: Show payment history and order tracking
4. **Refund Support**: Add refund endpoint for cancellations
5. **Production Credentials**: Replace test keys with live keys before going to production

---

## Files Modified/Created

✅ [demo/src/main/resources/application.properties](demo/src/main/resources/application.properties)
✅ [demo/pom.xml](demo/pom.xml)
✅ [demo/src/main/java/com/example/demo/config/RazorpayConfig.java](demo/src/main/java/com/example/demo/config/RazorpayConfig.java)
✅ [demo/src/main/java/com/example/demo/model/RazorpayPayment.java](demo/src/main/java/com/example/demo/model/RazorpayPayment.java)
✅ [demo/src/main/java/com/example/demo/repository/RazorpayPaymentRepository.java](demo/src/main/java/com/example/demo/repository/RazorpayPaymentRepository.java)
✅ [demo/src/main/java/com/example/demo/service/PaymentService.java](demo/src/main/java/com/example/demo/service/PaymentService.java)
✅ [demo/src/main/java/com/example/demo/controller/PaymentController.java](demo/src/main/java/com/example/demo/controller/PaymentController.java) (updated)
✅ [demo/frontend/index.html](demo/frontend/index.html) (added Razorpay script)
✅ [demo/frontend/src/App.jsx](demo/frontend/src/App.jsx) (added payment handler and UI)

---

All systems compiled successfully. Ready for testing! 🚀
