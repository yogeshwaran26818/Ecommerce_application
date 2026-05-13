package com.example.demo.service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.model.Address;
import com.example.demo.model.Cart;
import com.example.demo.model.CartItem;
import com.example.demo.model.OrderItem;
import com.example.demo.model.Orders;
import com.example.demo.model.Product;
import com.example.demo.model.RazorpayPayment;
import com.example.demo.model.RazorpayPayment.PaymentStatus;
import com.example.demo.repository.AddressRepository;
import com.example.demo.repository.CartItemRepository;
import com.example.demo.repository.CartRepository;
import com.example.demo.repository.OrderItemRepository;
import com.example.demo.repository.OrdersRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.RazorpayPaymentRepository;
import com.razorpay.RazorpayClient;

@Service
public class PaymentService {

	private final RazorpayClient razorpayClient;
	private final RazorpayPaymentRepository razorpayPaymentRepository;
	private final AddressRepository addressRepository;
	private final CartRepository cartRepository;
	private final CartItemRepository cartItemRepository;
	private final OrdersRepository ordersRepository;
	private final OrderItemRepository orderItemRepository;
	private final ProductRepository productRepository;
	private final HttpClient httpClient = HttpClient.newHttpClient();

	@Value("${razorpay.key.id}")
	private String keyId;
	
	@Value("${razorpay.key.secret}")
	private String keySecret;

	public PaymentService(RazorpayClient razorpayClient, RazorpayPaymentRepository razorpayPaymentRepository,
			AddressRepository addressRepository,
			CartRepository cartRepository, CartItemRepository cartItemRepository,
			OrdersRepository ordersRepository, OrderItemRepository orderItemRepository,
			ProductRepository productRepository) {
		this.razorpayClient = razorpayClient;
		this.razorpayPaymentRepository = razorpayPaymentRepository;
		this.addressRepository = addressRepository;
		this.cartRepository = cartRepository;
		this.cartItemRepository = cartItemRepository;
		this.ordersRepository = ordersRepository;
		this.orderItemRepository = orderItemRepository;
		this.productRepository = productRepository;
	}

	public CreateOrderResponse createOrder(Long cartId, Long customerId, AddressInput addressInput) {
		Cart cart = cartRepository.findByIdAndCustomerId(cartId, customerId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart not found"));

		if (!addressRepository.existsByCustomerId(customerId)) {
			if (addressInput == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Customer address is required before payment");
			}

			Address address = new Address();
			address.setAddressLineOne(addressInput.addressLineOne());
			address.setAddressLineTwo(addressInput.addressLineTwo());
			address.setCity(addressInput.city());
			address.setState(addressInput.state());
			address.setPostalCode(addressInput.postalCode());
			address.setCountry(addressInput.country());
			address.setAddressType(addressInput.addressType());
			address.setCustomer(cart.getCustomer());

			addressRepository.save(address);
		}

		List<CartItem> cartItems = cartItemRepository.findAllByCartIdAndCartCustomerId(cartId, customerId);

		if (cartItems.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart is empty");
		}

		BigDecimal totalAmount = BigDecimal.ZERO;
		for (CartItem item : cartItems) {
			if (item.getQuantity() == null || item.getQuantity() <= 0) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Invalid quantity found in cart item " + item.getId());
			}

			if (item.getUnitPrice() == null || item.getUnitPrice().compareTo(BigDecimal.ZERO) <= 0) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Invalid unit price found in cart item " + item.getId());
			}

			totalAmount = totalAmount.add(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
		}

		if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart total must be greater than zero");
		}

		try {
			JSONObject orderRequest = new JSONObject();
			orderRequest.put("amount", totalAmount.multiply(BigDecimal.valueOf(100)).longValue()); // Amount in paise
			orderRequest.put("currency", "INR");
			orderRequest.put("receipt", "receipt_" + cartId + "_" + System.currentTimeMillis());

			String credentials = keyId + ":" + keySecret;
			String authHeader = "Basic " + Base64.getEncoder()
					.encodeToString(credentials.getBytes(StandardCharsets.UTF_8));

			HttpRequest request = HttpRequest.newBuilder()
					.uri(URI.create("https://api.razorpay.com/v1/orders"))
					.header("Content-Type", "application/json")
					.header("Authorization", authHeader)
					.POST(HttpRequest.BodyPublishers.ofString(orderRequest.toString()))
					.build();

			HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
						"Razorpay order create failed: " + response.body());
			}

			JSONObject orderResponse = new JSONObject(response.body());
			String razorpayOrderId = orderResponse.getString("id");

			RazorpayPayment payment = new RazorpayPayment();
			payment.setRazorpayOrderId(razorpayOrderId);
			payment.setCustomer(cart.getCustomer());
			payment.setCart(cart);
			payment.setAmount(totalAmount);
			payment.setStatus(PaymentStatus.CREATED);
			payment.setPaymentDone(false);
			payment.setCreatedAt(LocalDateTime.now());

			razorpayPaymentRepository.save(payment);

			return new CreateOrderResponse(razorpayOrderId, totalAmount.longValue(), "INR");
		} catch (ResponseStatusException e) {
			throw e;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Failed to create Razorpay order: request interrupted");
		} catch (Exception e) {
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Failed to create Razorpay order: " + e.getMessage());
		}
	}

	@Transactional
	public VerifyPaymentResponse verifyPayment(String razorpayOrderId, String razorpayPaymentId,
			String razorpaySignature) {
		RazorpayPayment razorpayPayment = razorpayPaymentRepository.findByRazorpayOrderId(razorpayOrderId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

		String hmacMessage = razorpayOrderId + "|" + razorpayPaymentId;
		boolean isSignatureValid = verifySignature(hmacMessage, razorpaySignature);

		if (!isSignatureValid) {
			razorpayPayment.setStatus(PaymentStatus.FAILED);
			razorpayPayment.setPaymentDone(false);
			razorpayPayment.setUpdatedAt(LocalDateTime.now());
			razorpayPaymentRepository.save(razorpayPayment);

			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment signature");
		}

		// Update payment status to SUCCESS
		razorpayPayment.setRazorpayPaymentIdExternal(razorpayPaymentId);
		razorpayPayment.setRazorpaySignature(razorpaySignature);
		razorpayPayment.setStatus(PaymentStatus.SUCCESS);
		razorpayPayment.setPaymentDone(true);
		razorpayPayment.setUpdatedAt(LocalDateTime.now());
		razorpayPaymentRepository.save(razorpayPayment);

		// Get cart and customer
		Cart cart = razorpayPayment.getCart();
		List<CartItem> cartItems = cart.getCartItems();
		
		if (cartItems.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart is empty, cannot create order");
		}

		// Use the most recently saved customer address for the order.
		Address orderAddress = addressRepository.findTopByCustomerIdOrderByIdDesc(cart.getCustomer().getId())
				.orElse(null);
		if (orderAddress == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Customer must have an address to complete order");
		}

		// Create Orders record
		BigDecimal totalAmount = BigDecimal.ZERO;
		for (CartItem item : cartItems) {
			totalAmount = totalAmount.add(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
		}

		Orders order = new Orders();
		order.setOrderNumber("ORD-" + System.currentTimeMillis() + "-" + cart.getCustomer().getId());
		order.setOrderStatus("DELIVERY");
		order.setTotalAmount(totalAmount);
		order.setPlacedAt(LocalDateTime.now());
		order.setCustomer(cart.getCustomer());
		order.setAddress(orderAddress);

		Orders savedOrder = ordersRepository.save(order);

		// Create OrderItem records from CartItems
		for (CartItem cartItem : cartItems) {
			OrderItem orderItem = new OrderItem();
			orderItem.setQuantity(cartItem.getQuantity());
			orderItem.setUnitPrice(cartItem.getUnitPrice());
			orderItem.setLineTotal(cartItem.getUnitPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
			orderItem.setOrders(savedOrder);
			orderItem.setProduct(cartItem.getProduct());
			orderItemRepository.save(orderItem);
		}

		// Reduce product stock
		for (CartItem cartItem : cartItems) {
			Product product = cartItem.getProduct();
			int newStockQuantity = product.getStockQuantity() - cartItem.getQuantity();
			if (newStockQuantity < 0) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Insufficient stock for product: " + product.getProductName());
			}
			product.setStockQuantity(newStockQuantity);
			productRepository.save(product);
		}

		// Clear the cart
		cartItems.clear();
		cartRepository.save(cart);

		return new VerifyPaymentResponse(true, "Payment verified successfully", true);
	}

	private boolean verifySignature(String message, String signature) {
		try {
			javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
			mac.init(new javax.crypto.spec.SecretKeySpec(keySecret.getBytes(), "HmacSHA256"));
			byte[] digest = mac.doFinal(message.getBytes());
			StringBuilder hex = new StringBuilder(digest.length * 2);
			for (byte b : digest) {
				hex.append(String.format("%02x", b));
			}
			String calculatedSignature = hex.toString();
			return calculatedSignature.equals(signature);
		} catch (Exception e) {
			return false;
		}
	}

	public record CreateOrderResponse(String orderId, long amount, String currency) {
	}

	public record AddressInput(
			String addressLineOne,
			String addressLineTwo,
			String city,
			String state,
			String postalCode,
			String country,
			String addressType) {
	}

	public record VerifyPaymentResponse(boolean success, String message, boolean paymentDone) {
	}
}
