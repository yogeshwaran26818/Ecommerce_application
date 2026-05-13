import { useEffect, useMemo, useState } from 'react'
import opiImg from './assets/OPI.jpeg'
import heroImg from './assets/hero.png'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? ''

const TOKEN_KEYS = ['accessToken', 'token', 'authToken', 'jwt']

function clearAuthStorage() {
  localStorage.removeItem('accessToken')
  localStorage.removeItem('token')
  localStorage.removeItem('authToken')
  localStorage.removeItem('jwt')
  localStorage.removeItem('tokenType')
  localStorage.removeItem('role')
  localStorage.removeItem('customerId')
  localStorage.removeItem('vendorId')
  localStorage.removeItem('cartId')
}

function readStorage(keys) {
  for (const key of keys) {
    const value = localStorage.getItem(key)
    if (value) {
      return value
    }
  }
  return null
}

function getAuthToken() {
  const token = readStorage(TOKEN_KEYS)
  if (!token) {
    return null
  }
  return token.startsWith('Bearer ') ? token.slice(7).trim() : token
}

function apiPath(path) {
  return API_BASE_URL ? `${API_BASE_URL}${path}` : path
}

function getCurrentPath() {
  return window.location.pathname || '/'
}

function parseCustomerPath(path) {
  const match = path.match(/^\/customer\/(\d+)\/(products|cart|address|history)\/?$/)
  if (!match) {
    return null
  }

  return {
    customerId: Number(match[1]),
    page: match[2],
  }
}

function isLegacyCustomerPath(path) {
  return path === '/customer' || path === '/customer/products' || path === '/customer/cart' || path === '/customer/address'
}

function getCustomerProductsPath(customerId) {
  return `/customer/${customerId}/products`
}

function getCustomerCartPath(customerId) {
  return `/customer/${customerId}/cart`
}

function getCustomerAddressPath(customerId) {
  return `/customer/${customerId}/address`
}

function getCustomerHistoryPath(customerId) {
  return `/customer/${customerId}/history`
}

function formatCurrency(value) {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
  }).format(Number(value ?? 0))
}

function formatOrderDate(value) {
  if (!value) {
    return 'N/A'
  }

  const parsedDate = new Date(value)
  if (Number.isNaN(parsedDate.getTime())) {
    return String(value)
  }

  return parsedDate.toLocaleString('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  })
}

function sumOrderQuantity(items) {
  if (!Array.isArray(items)) {
    return 0
  }

  return items.reduce((total, item) => total + Number(item?.quantity ?? 0), 0)
}

function loadRazorpayCheckoutScript() {
  if (typeof window === 'undefined') {
    return Promise.reject(new Error('Razorpay checkout is only available in the browser.'))
  }

  if (window.Razorpay) {
    return Promise.resolve(window.Razorpay)
  }

  return new Promise((resolve, reject) => {
    const existingScript = document.querySelector('script[data-razorpay-checkout="true"]')

    if (existingScript) {
      existingScript.addEventListener('load', () => resolve(window.Razorpay))
      existingScript.addEventListener('error', () => reject(new Error('Unable to load Razorpay checkout.')))
      return
    }

    const script = document.createElement('script')
    script.src = 'https://checkout.razorpay.com/v1/checkout.js'
    script.async = true
    script.dataset.razorpayCheckout = 'true'
    script.onload = () => resolve(window.Razorpay)
    script.onerror = () => reject(new Error('Unable to load Razorpay checkout.'))
    document.head.appendChild(script)
  })
}

function isCustomerCartPath(path) {
  return parseCustomerPath(path)?.page === 'cart' || path === '/customer/cart'
}

function isCustomerProductsPath(path) {
  return parseCustomerPath(path)?.page === 'products' || path === '/customer/products' || path === '/customer'
}

function isCustomerAddressPath(path) {
  return parseCustomerPath(path)?.page === 'address' || path === '/customer/address'
}

function isCustomerHistoryPath(path) {
  return parseCustomerPath(path)?.page === 'history' || path === '/customer/history'
}

function isVendorPath(path) {
  return path === '/vendor' || path === '/vendor/products/new'
}

function isVendorAddProductPath(path) {
  return path === '/vendor/products/new'
}

function isLoginPath(path) {
  return path === '/' || path === '/login'
}

function updateBrowserPath(path, { replace = false } = {}) {
  const nextUrl = `${window.location.origin}${path}`
  if (replace) {
    window.history.replaceState({}, '', nextUrl)
  } else {
    window.history.pushState({}, '', nextUrl)
  }
}

function getVendorProfileId(profile) {
  return profile?.vendorId ?? profile?.id ?? null
}

function getCustomerProfileId(profile) {
  return profile?.customerId ?? profile?.id ?? null
}

function fileToDataUrl(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result ?? ''))
    reader.onerror = () => reject(new Error('Unable to read the selected image file.'))
    reader.readAsDataURL(file)
  })
}

async function apiRequest(path, { method = 'GET', body, auth = true } = {}) {
  const headers = {}

  if (auth) {
    const token = getAuthToken()
    if (!token) {
      throw new Error('Missing Bearer token in localStorage. Please login first.')
    }
    headers.Authorization = `Bearer ${token}`
  }

  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }

  const response = await fetch(apiPath(path), {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  })

  const contentType = response.headers.get('content-type') ?? ''
  const payload = contentType.includes('application/json')
    ? await response.json().catch(() => ({}))
    : await response.text().catch(() => '')

  if (!response.ok) {
    const message =
      typeof payload === 'string'
        ? payload
        : payload.message || payload.error || `Request failed with ${response.status}`

    const error = new Error(message)
    error.status = response.status
    error.payload = payload
    throw error
  }

  return payload
}

function App() {
  const [productImageSrc, setProductImageSrc] = useState(opiImg)
  const [appPath, setAppPath] = useState(getCurrentPath())

  const [isAuthenticated, setIsAuthenticated] = useState(Boolean(getAuthToken()))
  const [isCheckingAuth, setIsCheckingAuth] = useState(true)
  const [currentRole, setCurrentRole] = useState(localStorage.getItem('role') ?? '')

  const [authMode, setAuthMode] = useState('login')
  const [authLoading, setAuthLoading] = useState(false)
  const [authError, setAuthError] = useState('')
  const [authNotice, setAuthNotice] = useState('')
  const [registerRole, setRegisterRole] = useState('VENDOR')
  const [loginForm, setLoginForm] = useState({ email: '', password: '' })
  const [registerForm, setRegisterForm] = useState({ name: '', email: '', password: '' })

  const [vendorProfile, setVendorProfile] = useState(null)
  const [categories, setCategories] = useState([])
  const [vendorProducts, setVendorProducts] = useState([])
  const [isVendorLoading, setIsVendorLoading] = useState(false)
  const [vendorNotice, setVendorNotice] = useState('')
  const [vendorError, setVendorError] = useState('')

  const [customerProfile, setCustomerProfile] = useState(null)
  const [customerProducts, setCustomerProducts] = useState([])
  const [customerCart, setCustomerCart] = useState(null)
  const [customerCartItems, setCustomerCartItems] = useState([])
  const [customerOrders, setCustomerOrders] = useState([])
  const [customerOrderDetails, setCustomerOrderDetails] = useState({})
  const [isUpdatingCartItems, setIsUpdatingCartItems] = useState({})
  const [customerQuantities, setCustomerQuantities] = useState({})
  const [isCustomerLoading, setIsCustomerLoading] = useState(false)
  const [isCartLoading, setIsCartLoading] = useState(false)
  const [isOrderHistoryLoading, setIsOrderHistoryLoading] = useState(false)
  const [customerNotice, setCustomerNotice] = useState('')
  const [customerError, setCustomerError] = useState('')
  const [orderHistoryError, setOrderHistoryError] = useState('')
  const [isProcessingPayment, setIsProcessingPayment] = useState(false)
  const [isSubmittingAddress, setIsSubmittingAddress] = useState(false)
  const [pendingPaymentCartId, setPendingPaymentCartId] = useState(null)
  const [customerAddressForm, setCustomerAddressForm] = useState({
    addressLineOne: '',
    addressLineTwo: '',
    city: '',
    state: '',
    postalCode: '',
    country: '',
    addressType: 'HOME',
  })

  const [isCategoryLoading, setIsCategoryLoading] = useState(false)
  const [isProductLoading, setIsProductLoading] = useState(false)
  const [editingProductId, setEditingProductId] = useState(null)

  const isAddProductOpen = isVendorAddProductPath(appPath)

  const [categoryForm, setCategoryForm] = useState({ categoryName: '' })
  const [productForm, setProductForm] = useState({
    productName: '',
    description: '',
    productImage: '',
    productImageName: '',
    price: '',
    stockQuantity: '',
    categoryId: '',
    createdAt: '',
  })

  const isEditingProduct = editingProductId !== null

  const totalInventory = useMemo(
    () => vendorProducts.reduce((sum, item) => sum + Number(item.stockQuantity ?? 0), 0),
    [vendorProducts],
  )

  function navigateTo(path, options = {}) {
    updateBrowserPath(path, options)
    setAppPath(path)
  }

  useEffect(() => {
    const handlePopState = () => {
      setAppPath(getCurrentPath())
    }

    window.addEventListener('popstate', handlePopState)
    return () => window.removeEventListener('popstate', handlePopState)
  }, [])

  useEffect(() => {
    let active = true

    async function verifyTokenAndRole() {
      const token = getAuthToken()
      if (!token) {
        if (!active) {
          return
        }
        setIsAuthenticated(false)
        setCurrentRole('')
        setIsCheckingAuth(false)
        return
      }

      try {
        const profile = await apiRequest('/api/profile/vendor')
        if (!active) {
          return
        }

        setCurrentRole('VENDOR')
        localStorage.setItem('role', 'VENDOR')
        const vendorId = getVendorProfileId(profile)
        if (vendorId !== null && vendorId !== undefined) {
          localStorage.setItem('vendorId', String(vendorId))
        }
        setIsAuthenticated(true)
      } catch {
        try {
          await apiRequest('/api/profile/customer')
          if (!active) {
            return
          }
          setCurrentRole('CUSTOMER')
          localStorage.setItem('role', 'CUSTOMER')
          setIsAuthenticated(true)
        } catch {
          if (!active) {
            return
          }
          clearAuthStorage()
          setCurrentRole('')
          setIsAuthenticated(false)
        }
      } finally {
        if (active) {
          setIsCheckingAuth(false)
        }
      }
    }

    verifyTokenAndRole()

    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    if (isCheckingAuth) {
      return
    }

    if (!isAuthenticated) {
      if (!isLoginPath(appPath)) {
        navigateTo('/login', { replace: true })
      }
      return
    }

    if (currentRole === 'VENDOR' && !isVendorPath(appPath)) {
      navigateTo('/vendor', { replace: true })
      return
    }

    if (
      currentRole === 'CUSTOMER' &&
      !isCustomerProductsPath(appPath) &&
      !isCustomerCartPath(appPath) &&
      !isCustomerAddressPath(appPath) &&
      !isCustomerHistoryPath(appPath) &&
      !isLegacyCustomerPath(appPath)
    ) {
      navigateTo('/customer', { replace: true })
    }
  }, [isCheckingAuth, isAuthenticated, currentRole, appPath])

  useEffect(() => {
    if (!isAuthenticated || currentRole !== 'CUSTOMER') {
      return
    }

    const customerId = Number(getCustomerProfileId(customerProfile) ?? localStorage.getItem('customerId'))
    if (!Number.isFinite(customerId) || customerId <= 0) {
      return
    }

    const parsed = parseCustomerPath(appPath)
    if (parsed) {
      if (parsed.customerId !== customerId) {
        const target =
          parsed.page === 'cart'
            ? getCustomerCartPath(customerId)
            : parsed.page === 'address'
              ? getCustomerAddressPath(customerId)
              : parsed.page === 'history'
                ? getCustomerHistoryPath(customerId)
                : getCustomerProductsPath(customerId)
        navigateTo(target, { replace: true })
      }
      return
    }

    if (isLegacyCustomerPath(appPath)) {
      const target =
        appPath === '/customer/cart'
          ? getCustomerCartPath(customerId)
          : appPath === '/customer/address'
            ? getCustomerAddressPath(customerId)
            : appPath === '/customer/history'
              ? getCustomerHistoryPath(customerId)
              : getCustomerProductsPath(customerId)
      navigateTo(target, { replace: true })
      return
    }

    navigateTo(getCustomerProductsPath(customerId), { replace: true })
  }, [isAuthenticated, currentRole, customerProfile, appPath])

  useEffect(() => {
    if (!isAuthenticated || currentRole !== 'VENDOR') {
      return
    }

    let active = true

    async function loadVendorDashboard() {
      setIsVendorLoading(true)
      setVendorError('')
      setVendorNotice('')

      try {
        const [profile, categoriesResponse, productsResponse] = await Promise.all([
          apiRequest('/api/profile/vendor'),
          apiRequest('/api/categories'),
          apiRequest('/api/profile/vendor/products'),
        ])

        if (!active) {
          return
        }

        setVendorProfile(profile)
        setCategories(Array.isArray(categoriesResponse) ? categoriesResponse : [])
        setVendorProducts(Array.isArray(productsResponse) ? productsResponse : [])
        const vendorId = getVendorProfileId(profile)
        if (vendorId !== null && vendorId !== undefined) {
          localStorage.setItem('vendorId', String(vendorId))
        }
      } catch (requestError) {
        if (!active) {
          return
        }

        if (requestError.status === 401 || requestError.status === 403) {
          clearAuthStorage()
          setCurrentRole('')
          setIsAuthenticated(false)
          setAuthMode('login')
          setAuthError('Session expired. Please login again.')
          return
        }

        setVendorError(requestError.message)
      } finally {
        if (active) {
          setIsVendorLoading(false)
        }
      }
    }

    loadVendorDashboard()

    return () => {
      active = false
    }
  }, [isAuthenticated, currentRole])

  useEffect(() => {
    if (!isAuthenticated || currentRole !== 'CUSTOMER') {
      return
    }

    let active = true

    async function loadCustomerDashboard() {
      setIsCustomerLoading(true)
      setCustomerError('')
      setCustomerNotice('')

      try {
        const [profile, productsResponse] = await Promise.all([
          apiRequest('/api/profile/customer'),
          apiRequest('/api/products'),
        ])

        if (!active) {
          return
        }

        setCustomerProfile(profile)
        setCustomerProducts(Array.isArray(productsResponse) ? productsResponse : [])
        const customerId = getCustomerProfileId(profile)
        if (customerId !== null && customerId !== undefined) {
          localStorage.setItem('customerId', String(customerId))
        }
      } catch (requestError) {
        if (!active) {
          return
        }

        if (requestError.status === 401 || requestError.status === 403) {
          clearAuthStorage()
          setCurrentRole('')
          setIsAuthenticated(false)
          setAuthMode('login')
          setAuthError('Session expired. Please login again.')
          return
        }

        setCustomerError(requestError.message)
      } finally {
        if (active) {
          setIsCustomerLoading(false)
        }
      }
    }

    loadCustomerDashboard()

    return () => {
      active = false
    }
  }, [isAuthenticated, currentRole])

  async function handleLoginSubmit(event) {
    event.preventDefault()
    setAuthError('')
    setAuthNotice('')
    setAuthLoading(true)

    try {
      const payload = await apiRequest('/login', {
        method: 'POST',
        auth: false,
        body: {
          email: loginForm.email.trim(),
          password: loginForm.password,
        },
      })

      if (!payload?.accessToken) {
        throw new Error('Login response did not include accessToken.')
      }

      localStorage.setItem('accessToken', payload.accessToken)
      localStorage.setItem('tokenType', payload.tokenType ?? 'Bearer')
      if (payload.role) {
        localStorage.setItem('role', payload.role)
      }

      setCurrentRole(payload.role ?? '')
      setIsAuthenticated(true)
      setAuthError('')

      if (payload.role === 'VENDOR') {
        navigateTo('/vendor')
      } else if (payload.role === 'CUSTOMER') {
        try {
          const profile = await apiRequest('/api/profile/customer')
          const customerId = Number(getCustomerProfileId(profile))
          if (Number.isFinite(customerId) && customerId > 0) {
            localStorage.setItem('customerId', String(customerId))
            navigateTo(getCustomerProductsPath(customerId))
          } else {
            navigateTo('/customer')
          }
        } catch {
          navigateTo('/customer')
        }
      }
    } catch (requestError) {
      setAuthError(requestError.message)
    } finally {
      setAuthLoading(false)
    }
  }

  async function handleRegisterSubmit(event) {
    event.preventDefault()
    setAuthError('')
    setAuthNotice('')
    setAuthLoading(true)

    try {
      const endpoint = registerRole === 'VENDOR' ? '/register/vendor' : '/register/customer'
      const payload = await apiRequest(endpoint, {
        method: 'POST',
        auth: false,
        body: {
          name: registerForm.name.trim(),
          email: registerForm.email.trim(),
          password: registerForm.password,
        },
      })

      if (!payload?.accessToken) {
        throw new Error('Register response did not include accessToken.')
      }

      clearAuthStorage()
      setAuthMode('login')
      setIsAuthenticated(false)
      setCurrentRole('')
      navigateTo('/login')
      setAuthNotice(
        `${registerRole === 'VENDOR' ? 'Vendor' : 'Customer'} registration successful. Please login to continue.`,
      )
    } catch (requestError) {
      setAuthError(requestError.message)
    } finally {
      setAuthLoading(false)
    }
  }

  async function handleLogout() {
    setVendorNotice('')
    setVendorError('')
    setCustomerNotice('')
    setCustomerError('')

    try {
      await apiRequest('/logout', { method: 'POST' })
    } catch {
      // Ignore logout API errors and clear local auth state anyway.
    }

    clearAuthStorage()
    setVendorProfile(null)
    setCategories([])
    setVendorProducts([])
    setCustomerProfile(null)
    setCustomerProducts([])
    setCustomerCart(null)
    setCustomerCartItems([])
    setCustomerOrders([])
    setCustomerOrderDetails({})
    setIsOrderHistoryLoading(false)
    setOrderHistoryError('')
    setIsUpdatingCartItems({})
    setCustomerQuantities({})
    setCurrentRole('')
    setIsAuthenticated(false)
    setAuthMode('login')
    navigateTo('/login')
  }

  async function refreshVendorData() {
    const [profile, categoriesResponse, productsResponse] = await Promise.all([
      apiRequest('/api/profile/vendor'),
      apiRequest('/api/categories'),
      apiRequest('/api/profile/vendor/products'),
    ])

    setVendorProfile(profile)
    setCategories(Array.isArray(categoriesResponse) ? categoriesResponse : [])
    setVendorProducts(Array.isArray(productsResponse) ? productsResponse : [])
    const vendorId = getVendorProfileId(profile)
    if (vendorId !== null && vendorId !== undefined) {
      localStorage.setItem('vendorId', String(vendorId))
    }
  }

  async function resolveVendorProfile() {
    if (getVendorProfileId(vendorProfile)) {
      return vendorProfile
    }

    const profile = await apiRequest('/api/profile/vendor')
    setVendorProfile(profile)
    const vendorId = getVendorProfileId(profile)
    if (vendorId !== null && vendorId !== undefined) {
      localStorage.setItem('vendorId', String(vendorId))
    }
    return profile
  }

  async function resolveCustomerProfile() {
    if (getCustomerProfileId(customerProfile)) {
      return customerProfile
    }

    const profile = await apiRequest('/api/profile/customer')
    setCustomerProfile(profile)
    const customerId = getCustomerProfileId(profile)
    if (customerId !== null && customerId !== undefined) {
      localStorage.setItem('customerId', String(customerId))
    }
    return profile
  }

  async function ensureCustomerCart() {
    const customerProfileData = await resolveCustomerProfile()
    const customerId = getCustomerProfileId(customerProfileData)

    if (customerId === null || customerId === undefined) {
      throw new Error('Customer profile is not available.')
    }

    const cachedCartId = Number(localStorage.getItem('cartId'))
    if (Number.isFinite(cachedCartId) && cachedCartId > 0) {
      return cachedCartId
    }

    const cart = await apiRequest('/api/carts', {
      method: 'POST',
      body: { customerId },
    })

    const cartId = Number(cart?.id)
    if (!Number.isFinite(cartId) || cartId <= 0) {
      throw new Error('Cart could not be created.')
    }

    localStorage.setItem('cartId', String(cartId))
    setCustomerCart(cart)
    return cartId
  }

  async function loadCustomerCart() {
    setIsCartLoading(true)

    try {
      const cartId = await ensureCustomerCart()
      const [cartResponse, cartItemsResponse] = await Promise.all([
        apiRequest(`/api/carts/${cartId}`),
        apiRequest(`/api/carts/${cartId}/items`),
      ])

      setCustomerCart(cartResponse)
      setCustomerCartItems(Array.isArray(cartItemsResponse) ? cartItemsResponse : [])
    } catch (requestError) {
      setCustomerError(requestError.message)
    } finally {
      setIsCartLoading(false)
    }
  }

  async function openCustomerCartPage() {
    const profile = await resolveCustomerProfile()
    const customerId = Number(getCustomerProfileId(profile))
    if (Number.isFinite(customerId) && customerId > 0) {
      navigateTo(getCustomerCartPath(customerId))
    } else {
      navigateTo('/customer/cart')
    }
    await loadCustomerCart()
  }

  async function openCustomerHistoryPage() {
    const profile = await resolveCustomerProfile()
    const customerId = Number(getCustomerProfileId(profile))
    if (Number.isFinite(customerId) && customerId > 0) {
      navigateTo(getCustomerHistoryPath(customerId))
    } else {
      navigateTo('/customer/history')
    }
  }

  async function loadOrderResource(orderId, resource) {
    const endpointMap = {
      order: `/api/orders/${orderId}`,
      items: `/api/orders/${orderId}/items`,
    }

    const endpoint = endpointMap[resource]
    if (!endpoint) {
      return
    }

    setCustomerOrderDetails((prev) => ({
      ...prev,
      [orderId]: {
        ...(prev[orderId] ?? {}),
        loading: {
          ...(prev[orderId]?.loading ?? {}),
          [resource]: true,
        },
        errors: {
          ...(prev[orderId]?.errors ?? {}),
          [resource]: '',
        },
      },
    }))

    try {
      const response = await apiRequest(endpoint)
      setCustomerOrderDetails((prev) => ({
        ...prev,
        [orderId]: {
          ...(prev[orderId] ?? {}),
          [resource]: response,
          loading: {
            ...(prev[orderId]?.loading ?? {}),
            [resource]: false,
          },
          errors: {
            ...(prev[orderId]?.errors ?? {}),
            [resource]: '',
          },
        },
      }))
    } catch (requestError) {
      setCustomerOrderDetails((prev) => ({
        ...prev,
        [orderId]: {
          ...(prev[orderId] ?? {}),
          loading: {
            ...(prev[orderId]?.loading ?? {}),
            [resource]: false,
          },
          errors: {
            ...(prev[orderId]?.errors ?? {}),
            [resource]: requestError.message,
          },
        },
      }))
    }
  }

  async function handleCustomerAddToCart(product) {
    setCustomerError('')
    setCustomerNotice('')

    try {
      const cartId = await ensureCustomerCart()
      const quantity = Number(customerQuantities[product.id] ?? 1)
      const stockQuantity = Number(product?.stockQuantity ?? 0)

      if (!Number.isInteger(quantity) || quantity <= 0) {
        throw new Error('Please select a valid quantity.')
      }

      if (stockQuantity <= 0) {
        throw new Error(`${product.productName} is out of stock.`)
      }

      if (quantity > stockQuantity) {
        throw new Error(`${product.productName} is out of stock. Available quantity: ${stockQuantity}`)
      }

      await apiRequest(`/api/carts/${cartId}/items`, {
        method: 'POST',
        body: {
          productId: Number(product.id),
          quantity,
          unitPrice: Number(product.price ?? 0),
        },
      })

      setCustomerNotice(`${product.productName} added to your cart.`)
      await loadCustomerCart()
    } catch (requestError) {
      setCustomerError(requestError.message)
    }
  }

  async function handleCartItemQuantityChange(item, quantity) {
    if (!Number.isInteger(quantity) || quantity <= 0 || quantity === Number(item.quantity)) {
      return
    }

    const availableStock = Number(item?.stockQuantity ?? 0)
    if (availableStock > 0 && quantity > availableStock) {
      setCustomerError(`${item.productName ?? 'This product'} is out of stock. Available quantity: ${availableStock}`)
      return
    }

    setCustomerError('')
    setCustomerNotice('')
    setIsUpdatingCartItems((prev) => ({ ...prev, [item.id]: true }))

    try {
      const cartId = Number(customerCart?.id ?? localStorage.getItem('cartId'))
      if (!Number.isFinite(cartId) || cartId <= 0) {
        throw new Error('Cart is not available. Please open your cart again.')
      }

      const updatedItem = await apiRequest(`/api/carts/${cartId}/items/${item.id}`, {
        method: 'PUT',
        body: { quantity },
      })

      setCustomerCartItems((prev) =>
        prev.map((entry) =>
          Number(entry.id) === Number(item.id)
            ? {
                ...entry,
                ...updatedItem,
              }
            : entry,
        ),
      )
    } catch (requestError) {
      setCustomerError(requestError.message)
      await loadCustomerCart()
    } finally {
      setIsUpdatingCartItems((prev) => ({ ...prev, [item.id]: false }))
    }
  }

  async function handleDeleteCartItem(item) {
    setCustomerError('')
    setCustomerNotice('')
    setIsUpdatingCartItems((prev) => ({ ...prev, [item.id]: true }))

    try {
      const cartId = Number(customerCart?.id ?? localStorage.getItem('cartId'))
      if (!Number.isFinite(cartId) || cartId <= 0) {
        throw new Error('Cart is not available. Please open your cart again.')
      }

      await apiRequest(`/api/carts/${cartId}/items/${item.id}`, {
        method: 'DELETE',
      })

      setCustomerCartItems((prev) => prev.filter((entry) => Number(entry.id) !== Number(item.id)))
      setCustomerNotice('Item removed from your cart.')
    } catch (requestError) {
      setCustomerError(requestError.message)
      await loadCustomerCart()
    } finally {
      setIsUpdatingCartItems((prev) => ({ ...prev, [item.id]: false }))
    }
  }

  useEffect(() => {
    if (!isAuthenticated || currentRole !== 'CUSTOMER' || !isCustomerProductsPath(appPath)) {
      return
    }

    let active = true

    async function hydrateCartCount() {
      try {
        const cartId = await ensureCustomerCart()
        const cartItemsResponse = await apiRequest(`/api/carts/${cartId}/items`)

        if (!active) {
          return
        }

        setCustomerCartItems(Array.isArray(cartItemsResponse) ? cartItemsResponse : [])
      } catch {
        if (!active) {
          return
        }
      }
    }

    hydrateCartCount()

    return () => {
      active = false
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isAuthenticated, currentRole, appPath])

  useEffect(() => {
    if (!isAuthenticated || currentRole !== 'CUSTOMER' || !isCustomerHistoryPath(appPath)) {
      return
    }

    let active = true

    async function hydrateOrderHistory() {
      setIsOrderHistoryLoading(true)
      setOrderHistoryError('')

      try {
        const ordersResponse = await apiRequest('/api/orders')
        const orders = Array.isArray(ordersResponse) ? ordersResponse : []

        if (!active) {
          return
        }

        setCustomerOrders(orders)
        await Promise.all(orders.map((order) => loadOrderResource(order.id, 'items')))
      } catch (requestError) {
        if (!active) {
          return
        }

        setOrderHistoryError(requestError.message)
      } finally {
        if (active) {
          setIsOrderHistoryLoading(false)
        }
      }
    }

    hydrateOrderHistory()

    return () => {
      active = false
    }
  }, [isAuthenticated, currentRole, appPath])

  async function createOrderAndOpenRazorpay({ cartId, customerId, address }) {
    const requestBody = address ? { cartId, address } : { cartId }

    const orderResponse = await apiRequest('/api/payments/razorpay/create-order', {
      method: 'POST',
      body: requestBody,
    })

    const { orderId, amount, currency } = orderResponse
    const prefillEmail =
      customerProfile?.email || localStorage.getItem('email') || loginForm?.email || 'customer@example.com'

    const razorpayKeyId = import.meta.env.VITE_RAZORPAY_KEY_ID ?? 'rzp_test_SgAxJUl8XeHv9H'

    const options = {
      key: razorpayKeyId,
      amount: amount * 100,
      currency,
      name: 'E-Commerce Store',
      description: 'Cart Payment',
      order_id: orderId,
      handler: async (response) => {
        try {
          const verifyResponse = await apiRequest('/api/payments/razorpay/verify', {
            method: 'POST',
            body: {
              razorpayOrderId: orderId,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature,
            },
          })

          if (verifyResponse.success) {
            setCustomerNotice('Payment successful! Your cart has been cleared and order is being processed.')
            setCustomerCartItems([])
            setPendingPaymentCartId(null)

            try {
              const updatedProducts = await apiRequest('/api/products')
              setCustomerProducts(Array.isArray(updatedProducts) ? updatedProducts : [])
            } catch {
              // If product reload fails, still navigate to products page
            }

            setTimeout(() => {
              navigateTo(getCustomerProductsPath(customerId))
            }, 2000)
          } else {
            setCustomerError('Payment verification failed: ' + verifyResponse.message)
          }
        } catch (verifyError) {
          setCustomerError('Payment verification failed: ' + verifyError.message)
        }
      },
      prefill: {
        email: prefillEmail,
      },
      theme: {
        color: '#1c1917',
      },
    }

    const RazorpayCheckout = await loadRazorpayCheckoutScript()
    if (!RazorpayCheckout) {
      throw new Error('Razorpay checkout not available')
    }

    const razorpay = new RazorpayCheckout(options)
    razorpay.open()
  }

  async function handleInitiatePayment() {
    setCustomerError('')
    setCustomerNotice('')
    setIsProcessingPayment(true)

    let customerId = Number(getCustomerProfileId(customerProfile) ?? localStorage.getItem('customerId'))

    try {
      customerId = Number(getCustomerProfileId(customerProfile) ?? localStorage.getItem('customerId'))
      const cartId = Number(customerCart?.id ?? localStorage.getItem('cartId'))

      if (!Number.isFinite(customerId) || customerId <= 0) {
        throw new Error('Customer ID is not available')
      }

      if (!Number.isFinite(cartId) || cartId <= 0) {
        throw new Error('Cart ID is not available')
      }

      await createOrderAndOpenRazorpay({ cartId, customerId })
    } catch (requestError) {
      if (String(requestError.message || '').toLowerCase().includes('address is required before payment')) {
        setPendingPaymentCartId(
          Number.isFinite(Number(customerCart?.id ?? localStorage.getItem('cartId')))
            ? Number(customerCart?.id ?? localStorage.getItem('cartId'))
            : null,
        )
        if (Number.isFinite(customerId) && customerId > 0) {
          navigateTo(getCustomerAddressPath(customerId))
        } else {
          navigateTo('/customer/address')
        }
        setCustomerNotice('Please add your address to continue payment.')
        return
      }
      setCustomerError(requestError.message)
    } finally {
      setIsProcessingPayment(false)
    }
  }

  async function handleSubmitAddressForPayment(event) {
    event.preventDefault()
    setCustomerError('')
    setCustomerNotice('')
    setIsSubmittingAddress(true)

    try {
      const customerId = Number(getCustomerProfileId(customerProfile) ?? localStorage.getItem('customerId'))
      const cartId = Number(pendingPaymentCartId ?? customerCart?.id ?? localStorage.getItem('cartId'))

      if (!Number.isFinite(customerId) || customerId <= 0) {
        throw new Error('Customer ID is not available')
      }

      if (!Number.isFinite(cartId) || cartId <= 0) {
        throw new Error('Cart ID is not available')
      }

      const address = {
        addressLineOne: customerAddressForm.addressLineOne.trim(),
        addressLineTwo: customerAddressForm.addressLineTwo.trim(),
        city: customerAddressForm.city.trim(),
        state: customerAddressForm.state.trim(),
        postalCode: customerAddressForm.postalCode.trim(),
        country: customerAddressForm.country.trim(),
        addressType: customerAddressForm.addressType.trim(),
      }

      navigateTo(getCustomerCartPath(customerId))
      await createOrderAndOpenRazorpay({ cartId, customerId, address })
      setCustomerNotice('Address saved. Continue payment in Razorpay.')
    } catch (requestError) {
      setCustomerError(requestError.message)
    } finally {
      setIsSubmittingAddress(false)
    }
  }

  async function handleCreateCategory(event) {
    event.preventDefault()
    setVendorError('')
    setVendorNotice('')
    setIsCategoryLoading(true)

    try {
      await apiRequest('/api/categories', {
        method: 'POST',
        body: {
          categoryName: categoryForm.categoryName.trim(),
        },
      })

      setCategoryForm({ categoryName: '' })
      await refreshVendorData()
      setVendorNotice('Category created successfully.')
    } catch (requestError) {
      setVendorError(requestError.message)
    } finally {
      setIsCategoryLoading(false)
    }
  }

  async function handleCreateProduct(event) {
    event.preventDefault()
    setVendorError('')
    setVendorNotice('')
    setIsProductLoading(true)

    try {
      const profile = await resolveVendorProfile()

      const commonPayload = {
        productName: productForm.productName.trim(),
        description: productForm.description.trim(),
        productImage: productForm.productImage.trim(),
        price: Number(productForm.price),
        stockQuantity: Number(productForm.stockQuantity),
        categoryId: Number(productForm.categoryId),
      }

      if (isEditingProduct) {
        await apiRequest(`/api/products/${editingProductId}`, {
          method: 'PUT',
          body: commonPayload,
        })
      } else {
        await apiRequest('/api/products', {
          method: 'POST',
          body: {
            ...commonPayload,
            createdAt: productForm.createdAt ? productForm.createdAt : undefined,
            vendorId: Number(getVendorProfileId(profile)),
          },
        })
      }

      setProductForm({
        productName: '',
        description: '',
        productImage: '',
        productImageName: '',
        price: '',
        stockQuantity: '',
        categoryId: '',
        createdAt: '',
      })
      setEditingProductId(null)
      navigateTo('/vendor')
      await refreshVendorData()
      setVendorNotice(isEditingProduct ? 'Product updated successfully in DB.' : 'Product stored successfully in DB.')
    } catch (requestError) {
      setVendorError(requestError.message)
    } finally {
      setIsProductLoading(false)
    }
  }

  function handleEditVendorProduct(product) {
    setVendorError('')
    setVendorNotice('Editing selected product. Update fields and save.')
    setEditingProductId(Number(product.id))
    setProductForm({
      productName: product.productName ?? '',
      description: product.description ?? '',
      productImage: product.productImage ?? '',
      productImageName: '',
      price: String(product.price ?? ''),
      stockQuantity: String(product.stockQuantity ?? ''),
      categoryId: String(product.categoryId ?? ''),
      createdAt: '',
    })
    navigateTo('/vendor/products/new')
  }

  async function handleProductImageChange(event) {
    const file = event.target.files?.[0]

    if (!file) {
      setProductForm((prev) => ({
        ...prev,
        productImage: '',
        productImageName: '',
      }))
      return
    }

    const dataUrl = await fileToDataUrl(file)
    setProductForm((prev) => ({
      ...prev,
      productImage: dataUrl,
      productImageName: file.name,
    }))
  }

  if (isCheckingAuth) {
    return (
      <div className="grid min-h-screen place-items-center bg-stone-950 text-stone-200">
        <p className="rounded-xl border border-white/10 bg-white/5 px-4 py-3 text-sm">Checking login session...</p>
      </div>
    )
  }

  if (!isAuthenticated) {
    return (
      <div className="relative min-h-screen overflow-hidden bg-stone-950 text-stone-100">
        <div className="pointer-events-none absolute -left-20 top-0 h-72 w-72 rounded-full bg-amber-400/25 blur-3xl" />
        <div className="pointer-events-none absolute -right-16 top-20 h-80 w-80 rounded-full bg-cyan-300/15 blur-3xl" />

        <main className="relative mx-auto flex min-h-screen w-full max-w-6xl items-center justify-center px-6 py-10">
          <section className="grid w-full gap-6 rounded-3xl border border-white/10 bg-white/[0.03] p-6 shadow-2xl shadow-black/40 backdrop-blur-sm lg:grid-cols-2 lg:p-8">
            <div className="space-y-5">
              <p className="inline-block rounded-full border border-amber-300/40 bg-amber-300/10 px-3 py-1 text-xs uppercase tracking-[0.2em] text-amber-200">
                Vendor Control Center
              </p>
              <h1 className="font-headline text-4xl font-semibold leading-tight">Manage Your Catalog</h1>
              <p className="text-stone-300">
                Login as vendor to add categories and products with images. Product data is stored directly in your DB through API.
              </p>

              <img
                src={productImageSrc}
                alt="OPI phone"
                onError={() => setProductImageSrc(heroImg)}
                className="mx-auto aspect-[4/5] w-full max-w-xs rounded-2xl border border-white/10 object-cover"
              />
            </div>

            <div className="space-y-4 rounded-2xl border border-white/10 bg-stone-900/70 p-5">
              <div className="grid grid-cols-2 gap-2 rounded-xl bg-stone-800 p-1 text-sm">
                <button
                  type="button"
                  onClick={() => setAuthMode('login')}
                  className={`rounded-lg px-3 py-2 transition ${
                    authMode === 'login' ? 'bg-amber-300 text-stone-900' : 'text-stone-300 hover:bg-white/10'
                  }`}
                >
                  Login
                </button>
                <button
                  type="button"
                  onClick={() => setAuthMode('register')}
                  className={`rounded-lg px-3 py-2 transition ${
                    authMode === 'register' ? 'bg-amber-300 text-stone-900' : 'text-stone-300 hover:bg-white/10'
                  }`}
                >
                  Register
                </button>
              </div>

              {authMode === 'login' ? (
                <form className="space-y-3" onSubmit={handleLoginSubmit}>
                  <label className="block text-sm text-stone-300">
                    Email
                    <input
                      type="email"
                      required
                      value={loginForm.email}
                      onChange={(event) => setLoginForm((prev) => ({ ...prev, email: event.target.value }))}
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>

                  <label className="block text-sm text-stone-300">
                    Password
                    <input
                      type="password"
                      required
                      value={loginForm.password}
                      onChange={(event) => setLoginForm((prev) => ({ ...prev, password: event.target.value }))}
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>

                  <button
                    type="submit"
                    disabled={authLoading}
                    className="w-full rounded-xl bg-amber-300 px-4 py-2.5 font-medium text-stone-900 transition hover:bg-amber-200 disabled:cursor-not-allowed disabled:opacity-70"
                  >
                    {authLoading ? 'Logging in...' : 'Login'}
                  </button>
                </form>
              ) : (
                <form className="space-y-3" onSubmit={handleRegisterSubmit}>
                  <label className="block text-sm text-stone-300">
                    Register as
                    <select
                      value={registerRole}
                      onChange={(event) => setRegisterRole(event.target.value)}
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none"
                    >
                      <option value="VENDOR">Vendor</option>
                      <option value="CUSTOMER">Customer</option>
                    </select>
                  </label>

                  <label className="block text-sm text-stone-300">
                    Name
                    <input
                      type="text"
                      required
                      value={registerForm.name}
                      onChange={(event) => setRegisterForm((prev) => ({ ...prev, name: event.target.value }))}
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>

                  <label className="block text-sm text-stone-300">
                    Email
                    <input
                      type="email"
                      required
                      value={registerForm.email}
                      onChange={(event) => setRegisterForm((prev) => ({ ...prev, email: event.target.value }))}
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>

                  <label className="block text-sm text-stone-300">
                    Password
                    <input
                      type="password"
                      required
                      value={registerForm.password}
                      onChange={(event) => setRegisterForm((prev) => ({ ...prev, password: event.target.value }))}
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>

                  <button
                    type="submit"
                    disabled={authLoading}
                    className="w-full rounded-xl bg-amber-300 px-4 py-2.5 font-medium text-stone-900 transition hover:bg-amber-200 disabled:cursor-not-allowed disabled:opacity-70"
                  >
                    {authLoading ? 'Registering...' : 'Register'}
                  </button>
                </form>
              )}

              {authError ? (
                <p className="rounded-xl border border-rose-300/30 bg-rose-300/10 px-4 py-3 text-sm text-rose-100">
                  {authError}
                </p>
              ) : null}

              {authNotice ? (
                <p className="rounded-xl border border-emerald-300/30 bg-emerald-300/10 px-4 py-3 text-sm text-emerald-100">
                  {authNotice}
                </p>
              ) : null}
            </div>
          </section>
        </main>
      </div>
    )
  }

  if (currentRole === 'CUSTOMER') {
    return (
      <div className="relative min-h-screen overflow-hidden bg-stone-950 text-stone-100">
        <div className="pointer-events-none absolute -left-20 top-0 h-72 w-72 rounded-full bg-amber-400/20 blur-3xl" />
        <div className="pointer-events-none absolute -right-16 top-20 h-80 w-80 rounded-full bg-cyan-300/15 blur-3xl" />

        <header className="relative border-b border-white/10 bg-stone-900/80 backdrop-blur-md">
          <nav className="mx-auto flex w-full max-w-6xl items-center justify-between px-6 py-4">
            <div className="flex items-center gap-3">
              <div className="grid h-10 w-10 place-items-center rounded-2xl bg-amber-300 text-stone-900 shadow-lg shadow-amber-300/30">
                C
              </div>
              <div>
                <p className="font-headline text-lg leading-none">Customer Store</p>
                <p className="text-xs uppercase tracking-[0.2em] text-stone-400">Browse & Cart</p>
              </div>
            </div>

            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={openCustomerCartPage}
                disabled={isCartLoading}
                className="rounded-full border border-white/20 bg-white/5 px-4 py-2 text-sm transition hover:border-amber-300/60 hover:bg-amber-300/10 disabled:cursor-not-allowed disabled:opacity-60"
              >
                Cart{customerCartItems.length > 0 ? `: ${customerCartItems.length}` : ''}
              </button>

              <button
                type="button"
                onClick={openCustomerHistoryPage}
                className="rounded-full border border-white/20 bg-white/5 px-4 py-2 text-sm transition hover:border-cyan-300/60 hover:bg-cyan-300/10"
              >
                History
              </button>

              <button
                type="button"
                onClick={handleLogout}
                className="rounded-full border border-white/20 bg-white/5 px-4 py-2 text-sm transition hover:border-white/40 hover:bg-white/10"
              >
                Logout
              </button>
            </div>
          </nav>
        </header>

        <main className="relative mx-auto w-full max-w-6xl px-6 py-8 sm:py-12">
          <section className="mb-8 grid gap-4 sm:grid-cols-3">
            <article className="rounded-2xl border border-white/10 bg-white/[0.03] p-5">
              <p className="text-xs uppercase tracking-[0.2em] text-stone-400">Customer</p>
              <p className="mt-2 font-headline text-xl text-amber-200">{customerProfile?.name ?? 'Loading...'}</p>
              <p className="text-sm text-stone-400">{customerProfile?.email ?? ''}</p>
            </article>
            <article className="rounded-2xl border border-white/10 bg-white/[0.03] p-5">
              <p className="text-xs uppercase tracking-[0.2em] text-stone-400">Products</p>
              <p className="mt-2 font-headline text-3xl text-emerald-200">{customerProducts.length}</p>
            </article>
            <article className="rounded-2xl border border-white/10 bg-white/[0.03] p-5">
              <p className="text-xs uppercase tracking-[0.2em] text-stone-400">Cart Items</p>
              <p className="mt-2 font-headline text-3xl text-cyan-200">{customerCartItems.length}</p>
            </article>
          </section>

          {customerError ? (
            <p className="mb-6 rounded-xl border border-rose-300/30 bg-rose-300/10 px-4 py-3 text-sm text-rose-100">
              {customerError}
            </p>
          ) : null}

          {customerNotice ? (
            <p className="mb-6 rounded-xl border border-emerald-300/30 bg-emerald-300/10 px-4 py-3 text-sm text-emerald-100">
              {customerNotice}
            </p>
          ) : null}

          {isCustomerHistoryPath(appPath) ? (
            <section className="rounded-3xl border border-white/10 bg-white/[0.03] p-6">
              <div className="mb-5 flex items-center justify-between gap-3">
                <div>
                  <h2 className="font-headline text-2xl">Order History</h2>
                  <p className="mt-2 text-sm text-stone-400">Open the order APIs for each previous purchase.</p>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    const customerId = Number(getCustomerProfileId(customerProfile) ?? localStorage.getItem('customerId'))
                    if (Number.isFinite(customerId) && customerId > 0) {
                      navigateTo(getCustomerProductsPath(customerId))
                    } else {
                      navigateTo('/customer/products')
                    }
                  }}
                  className="rounded-full border border-white/20 px-4 py-2 text-sm transition hover:bg-white/10"
                >
                  Back to Products
                </button>
              </div>

              {isOrderHistoryLoading ? <p className="text-stone-300">Loading order history...</p> : null}

              {orderHistoryError ? (
                <p className="mb-5 rounded-xl border border-rose-300/30 bg-rose-300/10 px-4 py-3 text-sm text-rose-100">
                  {orderHistoryError}
                </p>
              ) : null}

              {!isOrderHistoryLoading && customerOrders.length === 0 && !orderHistoryError ? (
                <p className="rounded-xl border border-white/10 bg-stone-900/60 px-4 py-4 text-sm text-stone-300">
                  No orders found yet.
                </p>
              ) : null}

              <div className="grid gap-4">
                {customerOrders.map((order) => {
                  const orderDetails = customerOrderDetails[order.id] ?? {}
                  const orderItems = Array.isArray(orderDetails.items) ? orderDetails.items : []
                  const purchaseQuantity = sumOrderQuantity(orderItems)

                  return (
                    <article key={order.id} className="rounded-2xl border border-white/10 bg-stone-900/70 p-5">
                      <div className="flex flex-col gap-3 lg:flex-row lg:items-start lg:justify-between">
                        <div>
                          <p className="text-xs uppercase tracking-[0.2em] text-stone-500">Order #{order.id}</p>
                          <h3 className="mt-1 font-headline text-xl text-stone-100">{order.orderNumber ?? 'Order'}</h3>
                          <p className="mt-1 text-sm text-stone-400">Placed at: {formatOrderDate(order.placedAt)}</p>
                        </div>
                        <div className="grid gap-2 text-sm text-stone-300 sm:grid-cols-2 lg:grid-cols-4">
                          <div className="rounded-xl border border-white/10 bg-white/5 px-3 py-2">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">Status</p>
                            <p className="text-stone-100">{order.orderStatus ?? 'N/A'}</p>
                          </div>
                          <div className="rounded-xl border border-white/10 bg-white/5 px-3 py-2">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">Quantity</p>
                            <p className="text-stone-100">
                              {orderDetails.loading?.items ? 'Loading...' : purchaseQuantity > 0 ? purchaseQuantity : '0'}
                            </p>
                          </div>
                          <div className="rounded-xl border border-white/10 bg-white/5 px-3 py-2">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">Purchase Date</p>
                            <p className="text-stone-100">{formatOrderDate(order.placedAt)}</p>
                          </div>
                          <div className="rounded-xl border border-white/10 bg-white/5 px-3 py-2">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">Total Price</p>
                            <p className="text-stone-100">{formatCurrency(order.totalAmount)}</p>
                          </div>
                        </div>
                      </div>

                      <div className="mt-4 flex flex-wrap gap-2">
                        {[
                          ['order', 'Order'],
                          ['items', 'Items'],
                        ].map(([resource, label]) => (
                          <button
                            key={resource}
                            type="button"
                            onClick={() => loadOrderResource(order.id, resource)}
                            disabled={Boolean(orderDetails.loading?.[resource])}
                            className="rounded-full border border-white/15 bg-white/5 px-3 py-1.5 text-sm transition hover:border-cyan-300/50 hover:bg-cyan-300/10 disabled:cursor-not-allowed disabled:opacity-60"
                          >
                            {orderDetails.loading?.[resource] ? `Loading ${label}...` : label}
                          </button>
                        ))}
                      </div>

                      <div className="mt-4 grid gap-3 lg:grid-cols-2">
                        {orderDetails.errors?.order ? (
                          <p className="rounded-xl border border-rose-300/30 bg-rose-300/10 px-4 py-3 text-sm text-rose-100 lg:col-span-2">
                            Order: {orderDetails.errors.order}
                          </p>
                        ) : null}
                        {orderDetails.errors?.items ? (
                          <p className="rounded-xl border border-rose-300/30 bg-rose-300/10 px-4 py-3 text-sm text-rose-100 lg:col-span-2">
                            Items: {orderDetails.errors.items}
                          </p>
                        ) : null}

                        {orderDetails.order ? (
                          <div className="rounded-2xl border border-white/10 bg-white/[0.03] p-4 text-sm text-stone-300">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">/api/orders/{order.id}</p>
                            <pre className="mt-3 overflow-x-auto whitespace-pre-wrap break-words text-xs leading-6 text-stone-200">{JSON.stringify(orderDetails.order, null, 2)}</pre>
                          </div>
                        ) : null}

                        {Array.isArray(orderDetails.items) ? (
                          <div className="rounded-2xl border border-white/10 bg-white/[0.03] p-4 text-sm text-stone-300">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">/api/orders/{order.id}/items</p>
                            <div className="mt-3 space-y-2 text-sm text-stone-200">
                              {orderDetails.items.map((item) => (
                                <div key={item.id} className="rounded-xl border border-white/10 bg-stone-950/60 px-3 py-2">
                                  <p className="font-medium text-stone-100">Product #{item.productId ?? item.id}</p>
                                  <p className="text-stone-400">
                                    Quantity: {item.quantity ?? 'N/A'} | Unit Price: {formatCurrency(item.unitPrice)} | Line Total: {formatCurrency(item.lineTotal)}
                                  </p>
                                </div>
                              ))}
                            </div>
                          </div>
                        ) : null}

                        {orderDetails.payment ? (
                          <div className="rounded-2xl border border-white/10 bg-white/[0.03] p-4 text-sm text-stone-300">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">/api/orders/{order.id}/payment</p>
                            <pre className="mt-3 overflow-x-auto whitespace-pre-wrap break-words text-xs leading-6 text-stone-200">{JSON.stringify(orderDetails.payment, null, 2)}</pre>
                          </div>
                        ) : null}

                        {orderDetails.shipment ? (
                          <div className="rounded-2xl border border-white/10 bg-white/[0.03] p-4 text-sm text-stone-300">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">/api/orders/{order.id}/shipment</p>
                            <pre className="mt-3 overflow-x-auto whitespace-pre-wrap break-words text-xs leading-6 text-stone-200">{JSON.stringify(orderDetails.shipment, null, 2)}</pre>
                          </div>
                        ) : null}

                        {orderDetails.invoice ? (
                          <div className="rounded-2xl border border-white/10 bg-white/[0.03] p-4 text-sm text-stone-300">
                            <p className="text-xs uppercase tracking-[0.2em] text-stone-500">/api/orders/{order.id}/invoice</p>
                            <pre className="mt-3 overflow-x-auto whitespace-pre-wrap break-words text-xs leading-6 text-stone-200">{JSON.stringify(orderDetails.invoice, null, 2)}</pre>
                          </div>
                        ) : null}
                      </div>
                    </article>
                  )
                })}
              </div>
            </section>
          ) : isCustomerAddressPath(appPath) ? (
            <section className="rounded-3xl border border-white/10 bg-white/[0.03] p-6">
              <div className="mb-5 flex items-center justify-between gap-3">
                <div>
                  <h2 className="font-headline text-2xl">Add Delivery Address</h2>
                  <p className="mt-2 text-sm text-stone-400">Payment requires at least one saved customer address.</p>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    const customerId = Number(getCustomerProfileId(customerProfile) ?? localStorage.getItem('customerId'))
                    if (Number.isFinite(customerId) && customerId > 0) {
                      navigateTo(getCustomerCartPath(customerId))
                    } else {
                      navigateTo('/customer/cart')
                    }
                  }}
                  className="rounded-full border border-white/20 px-4 py-2 text-sm transition hover:bg-white/10"
                >
                  Back to Cart
                </button>
              </div>

              <form className="grid gap-4 rounded-2xl border border-white/10 bg-stone-900/70 p-5" onSubmit={handleSubmitAddressForPayment}>
                <label className="block text-sm text-stone-300">
                  Address line 1
                  <input
                    type="text"
                    required
                    value={customerAddressForm.addressLineOne}
                    onChange={(event) =>
                      setCustomerAddressForm((prev) => ({
                        ...prev,
                        addressLineOne: event.target.value,
                      }))
                    }
                    className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                  />
                </label>

                <label className="block text-sm text-stone-300">
                  Address line 2 (optional)
                  <input
                    type="text"
                    value={customerAddressForm.addressLineTwo}
                    onChange={(event) =>
                      setCustomerAddressForm((prev) => ({
                        ...prev,
                        addressLineTwo: event.target.value,
                      }))
                    }
                    className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                  />
                </label>

                <div className="grid gap-3 sm:grid-cols-2">
                  <label className="block text-sm text-stone-300">
                    City
                    <input
                      type="text"
                      required
                      value={customerAddressForm.city}
                      onChange={(event) =>
                        setCustomerAddressForm((prev) => ({
                          ...prev,
                          city: event.target.value,
                        }))
                      }
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>
                  <label className="block text-sm text-stone-300">
                    State
                    <input
                      type="text"
                      required
                      value={customerAddressForm.state}
                      onChange={(event) =>
                        setCustomerAddressForm((prev) => ({
                          ...prev,
                          state: event.target.value,
                        }))
                      }
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <label className="block text-sm text-stone-300">
                    Postal code
                    <input
                      type="text"
                      required
                      value={customerAddressForm.postalCode}
                      onChange={(event) =>
                        setCustomerAddressForm((prev) => ({
                          ...prev,
                          postalCode: event.target.value,
                        }))
                      }
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>
                  <label className="block text-sm text-stone-300">
                    Country
                    <input
                      type="text"
                      required
                      value={customerAddressForm.country}
                      onChange={(event) =>
                        setCustomerAddressForm((prev) => ({
                          ...prev,
                          country: event.target.value,
                        }))
                      }
                      className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                    />
                  </label>
                </div>

                <label className="block text-sm text-stone-300">
                  Address type
                  <select
                    required
                    value={customerAddressForm.addressType}
                    onChange={(event) =>
                      setCustomerAddressForm((prev) => ({
                        ...prev,
                        addressType: event.target.value,
                      }))
                    }
                    className="mt-1 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none"
                  >
                    <option value="HOME">HOME</option>
                    <option value="WORK">WORK</option>
                    <option value="OTHER">OTHER</option>
                  </select>
                </label>

                <button
                  type="submit"
                  disabled={isSubmittingAddress || isProcessingPayment}
                  className="rounded-xl bg-amber-300 px-4 py-2.5 font-medium text-stone-900 transition hover:bg-amber-200 disabled:cursor-not-allowed disabled:opacity-70"
                >
                  {isSubmittingAddress ? 'Saving address...' : 'Save Address and Continue Payment'}
                </button>
              </form>
            </section>
          ) : isCustomerCartPath(appPath) ? (
            <section className="rounded-3xl border border-white/10 bg-white/[0.03] p-6">
              <div className="mb-5 flex items-center justify-between gap-3">
                <div>
                  <h2 className="font-headline text-2xl">My Cart</h2>
                  <p className="mt-2 text-sm text-stone-400">Items currently in your personal cart.</p>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    const customerId = Number(getCustomerProfileId(customerProfile) ?? localStorage.getItem('customerId'))
                    if (Number.isFinite(customerId) && customerId > 0) {
                      navigateTo(getCustomerProductsPath(customerId))
                    } else {
                      navigateTo('/customer/products')
                    }
                  }}
                  className="rounded-full border border-white/20 px-4 py-2 text-sm transition hover:bg-white/10"
                >
                  Back to Products
                </button>
              </div>

              {isCartLoading ? <p className="text-stone-300">Loading cart...</p> : null}

              {customerCart ? (
                <div className="mb-5 grid gap-3 rounded-2xl border border-white/10 bg-stone-900/70 p-4 text-sm text-stone-300 sm:grid-cols-3">
                  <div>
                    <p className="text-xs uppercase tracking-[0.2em] text-stone-500">Cart ID</p>
                    <p className="text-stone-100">{customerCart.id}</p>
                  </div>
                  <div>
                    <p className="text-xs uppercase tracking-[0.2em] text-stone-500">Customer ID</p>
                    <p className="text-stone-100">{customerCart.customerId}</p>
                  </div>
                  <div>
                    <p className="text-xs uppercase tracking-[0.2em] text-stone-500">Created At</p>
                    <p className="text-stone-100">{customerCart.createdAt ?? 'N/A'}</p>
                  </div>
                </div>
              ) : null}

              {!isCartLoading && customerCartItems.length === 0 ? (
                <p className="rounded-xl border border-white/10 bg-stone-900/60 px-4 py-4 text-sm text-stone-300">
                  Your cart is empty.
                </p>
              ) : null}

              <div className="grid gap-4 md:grid-cols-2">
                {customerCartItems.map((item) => (
                  <article key={item.id} className="rounded-2xl border border-white/10 bg-stone-900/70 p-4">
                    <div className="mb-2 flex items-center justify-between">
                      <p className="text-sm text-stone-400">Item #{item.id}</p>
                      <div className="flex items-center gap-3">
                        <label className="flex items-center gap-2 text-sm text-stone-300">
                          <span className="text-amber-200">Qty</span>
                          <input
                            type="number"
                            min="1"
                            max={Math.max(1, Number(item.stockQuantity ?? 1))}
                            step="1"
                            value={item.quantity}
                            disabled={Boolean(isUpdatingCartItems[item.id])}
                            onChange={(event) => {
                              const nextQuantity = Number(event.target.value)
                              if (!Number.isInteger(nextQuantity) || nextQuantity <= 0) {
                                return
                              }
                              handleCartItemQuantityChange(item, nextQuantity)
                            }}
                            className="w-20 rounded-lg border border-white/15 bg-stone-950 px-2 py-1 text-stone-100 outline-none focus:border-amber-300/60 disabled:cursor-not-allowed disabled:opacity-60"
                          />
                        </label>

                        <button
                          type="button"
                          onClick={() => handleDeleteCartItem(item)}
                          disabled={Boolean(isUpdatingCartItems[item.id])}
                          aria-label="Delete cart item"
                          title="Delete cart item"
                          className="rounded-lg border border-rose-300/30 bg-rose-300/10 px-3 py-1.5 text-sm text-rose-100 transition hover:bg-rose-300/20 disabled:cursor-not-allowed disabled:opacity-60"
                        >
                          <svg
                            xmlns="http://www.w3.org/2000/svg"
                            viewBox="0 0 24 24"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth="1.8"
                            className="h-4 w-4"
                            aria-hidden="true"
                          >
                            <path d="M3 6h18" />
                            <path d="M8 6V4h8v2" />
                            <path d="M6 6l1 14h10l1-14" />
                            <path d="M10 10v7" />
                            <path d="M14 10v7" />
                          </svg>
                        </button>
                      </div>
                    </div>
                    <p className="text-stone-100">Product ID: {item.productId}</p>
                    <p className="text-stone-300">Unit Price: {new Intl.NumberFormat('en-IN', {
                      style: 'currency',
                      currency: 'INR',
                      maximumFractionDigits: 0,
                    }).format(Number(item.unitPrice ?? 0))}</p>
                    <p className="text-stone-300">Subtotal: {new Intl.NumberFormat('en-IN', {
                      style: 'currency',
                      currency: 'INR',
                      maximumFractionDigits: 0,
                    }).format(Number(item.unitPrice ?? 0) * item.quantity)}</p>
                    <p className="text-stone-300">Added At: {item.addedAt ?? 'N/A'}</p>
                  </article>
                ))}
              </div>

              {customerCartItems.length > 0 ? (
                <div className="mt-6 rounded-2xl border border-white/10 bg-stone-900/70 p-4">
                  <div className="mb-4 flex items-center justify-between border-b border-white/10 pb-4">
                    <p className="text-lg font-semibold text-stone-100">Total Amount</p>
                    <p className="text-2xl font-bold text-emerald-200">
                      {new Intl.NumberFormat('en-IN', {
                        style: 'currency',
                        currency: 'INR',
                        maximumFractionDigits: 0,
                      }).format(
                        customerCartItems.reduce(
                          (sum, item) => sum + Number(item.unitPrice ?? 0) * item.quantity,
                          0,
                        ),
                      )}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={handleInitiatePayment}
                    disabled={isProcessingPayment || customerCartItems.length === 0}
                    className="w-full rounded-lg bg-gradient-to-r from-emerald-500 to-cyan-500 px-4 py-3 font-semibold text-stone-900 transition hover:from-emerald-400 hover:to-cyan-400 disabled:cursor-not-allowed disabled:from-stone-600 disabled:to-stone-600 disabled:text-stone-400"
                  >
                    {isProcessingPayment ? 'Processing...' : 'Proceed to Pay'}
                  </button>
                </div>
              ) : null}
            </section>
          ) : (
            <section className="rounded-3xl border border-white/10 bg-white/[0.03] p-6">
              <div className="mb-6 flex items-center justify-between gap-3">
                <div>
                  <h2 className="font-headline text-2xl">Products from DB</h2>
                  <p className="mt-2 text-sm text-stone-400">Browse products stored by vendors and add them to your cart.</p>
                </div>
                {isCustomerLoading ? <p className="text-sm text-stone-300">Loading products...</p> : null}
              </div>

              {!isCustomerLoading && customerProducts.length === 0 ? (
                <p className="rounded-xl border border-white/10 bg-stone-900/60 px-4 py-4 text-sm text-stone-300">
                  No products available yet.
                </p>
              ) : null}

              <div className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">
                {customerProducts.map((product) => (
                  <article
                    key={product.id}
                    className="overflow-hidden rounded-3xl border border-white/10 bg-stone-900/70 shadow-lg shadow-black/20"
                  >
                    <img
                      src={product.productImage || heroImg}
                      alt={product.productName}
                      onError={(event) => {
                        event.currentTarget.src = heroImg
                      }}
                      className="h-48 w-full object-cover"
                    />

                    <div className="space-y-3 p-4">
                      <div>
                        <p className="font-headline text-xl text-stone-100">{product.productName}</p>
                        <p className="mt-1 text-sm text-stone-400">Category ID: {product.categoryId}</p>
                      </div>

                      <p className="text-sm leading-6 text-stone-300">{product.description}</p>

                      <div className="flex items-center justify-between text-sm">
                        <span className="text-emerald-200">
                          {new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 }).format(
                            Number(product.price ?? 0),
                          )}
                        </span>
                        <span className="text-stone-400">Stock: {product.stockQuantity}</span>
                      </div>

                      <label className="flex items-center justify-between gap-3 rounded-2xl border border-white/10 bg-white/5 px-3 py-2 text-sm text-stone-300">
                        Quantity
                        <select
                          value={customerQuantities[product.id] ?? 1}
                          disabled={Number(product.stockQuantity ?? 0) <= 0}
                          onChange={(event) =>
                            setCustomerQuantities((prev) => ({
                              ...prev,
                              [product.id]: Number(event.target.value),
                            }))
                          }
                          className="rounded-lg border border-white/15 bg-stone-950 px-2 py-1 text-stone-100 outline-none"
                        >
                          {Array.from({ length: Math.max(1, Math.min(10, Number(product.stockQuantity ?? 0))) }, (_, i) => i + 1).map((value) => (
                            <option key={value} value={value}>
                              {value}
                            </option>
                          ))}
                        </select>
                      </label>

                      <button
                        type="button"
                        onClick={() => handleCustomerAddToCart(product)}
                        disabled={Number(product.stockQuantity ?? 0) <= 0}
                        className="w-full rounded-2xl bg-amber-300 px-4 py-3 font-medium text-stone-900 transition hover:bg-amber-200 disabled:cursor-not-allowed disabled:bg-stone-500 disabled:text-stone-200"
                      >
                        {Number(product.stockQuantity ?? 0) <= 0 ? 'Out of Stock' : 'Add to Cart'}
                      </button>
                    </div>
                  </article>
                ))}
              </div>
            </section>
          )}
        </main>
      </div>
    )
  }

  if (currentRole !== 'VENDOR') {
    return (
      <div className="grid min-h-screen place-items-center bg-stone-950 px-6 text-stone-100">
        <div className="w-full max-w-xl rounded-2xl border border-white/10 bg-white/[0.03] p-6 text-center">
          <h1 className="font-headline text-3xl">Unsupported role</h1>
          <p className="mt-3 text-stone-300">
            Login with a vendor or customer account to continue.
          </p>
          <button
            type="button"
            onClick={handleLogout}
            className="mt-6 rounded-xl border border-white/20 px-4 py-2 text-sm hover:bg-white/10"
          >
            Logout
          </button>
        </div>
      </div>
    )
  }

  return (
    <div className="relative min-h-screen overflow-hidden bg-stone-950 text-stone-100">
      <div className="pointer-events-none absolute -left-20 top-0 h-72 w-72 rounded-full bg-amber-400/20 blur-3xl" />
      <div className="pointer-events-none absolute -right-16 top-20 h-80 w-80 rounded-full bg-emerald-300/15 blur-3xl" />

      <header className="relative border-b border-white/10 bg-stone-900/80 backdrop-blur-md">
        <nav className="mx-auto flex w-full max-w-6xl items-center justify-between px-6 py-4">
          <div className="flex items-center gap-3">
            <div className="grid h-10 w-10 place-items-center rounded-2xl bg-amber-300 text-stone-900 shadow-lg shadow-amber-300/30">
              V
            </div>
            <div>
              <p className="font-headline text-lg leading-none">Vendor Studio</p>
              <p className="text-xs uppercase tracking-[0.2em] text-stone-400">Catalog Management</p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => {
                if (isAddProductOpen) {
                  setEditingProductId(null)
                  setProductForm({
                    productName: '',
                    description: '',
                    productImage: '',
                    productImageName: '',
                    price: '',
                    stockQuantity: '',
                    categoryId: '',
                    createdAt: '',
                  })
                  navigateTo('/vendor')
                  return
                }
                navigateTo('/vendor/products/new')
              }}
              className="rounded-full border border-white/20 bg-white/5 px-4 py-2 text-sm transition hover:border-emerald-300/60 hover:bg-emerald-300/10"
            >
              {isAddProductOpen ? 'Close Product Form' : 'Add Product'}
            </button>

            <button
              type="button"
              onClick={handleLogout}
              className="rounded-full border border-white/20 bg-white/5 px-4 py-2 text-sm transition hover:border-white/40 hover:bg-white/10"
            >
              Logout
            </button>
          </div>
        </nav>
      </header>

      <main className="relative mx-auto w-full max-w-6xl px-6 py-8 sm:py-12">
        <section className="mb-8 grid gap-4 sm:grid-cols-3">
          <article className="rounded-2xl border border-white/10 bg-white/[0.03] p-5">
            <p className="text-xs uppercase tracking-[0.2em] text-stone-400">Vendor</p>
            <p className="mt-2 font-headline text-xl text-amber-200">{vendorProfile?.vendorName ?? 'Loading...'}</p>
            <p className="text-sm text-stone-400">{vendorProfile?.email ?? ''}</p>
          </article>
          <article className="rounded-2xl border border-white/10 bg-white/[0.03] p-5">
            <p className="text-xs uppercase tracking-[0.2em] text-stone-400">Products</p>
            <p className="mt-2 font-headline text-3xl text-emerald-200">{vendorProducts.length}</p>
          </article>
          <article className="rounded-2xl border border-white/10 bg-white/[0.03] p-5">
            <p className="text-xs uppercase tracking-[0.2em] text-stone-400">Total Stock</p>
            <p className="mt-2 font-headline text-3xl text-cyan-200">{totalInventory}</p>
          </article>
        </section>

        <section className="grid gap-6 lg:grid-cols-2">
          <article className="rounded-3xl border border-white/10 bg-white/[0.03] p-6">
            <h2 className="font-headline text-2xl">Create Category</h2>
            <p className="mt-2 text-sm text-stone-400">Add category first, then map product to it.</p>

            <form className="mt-4 space-y-3" onSubmit={handleCreateCategory}>
              <input
                type="text"
                required
                placeholder="Category name"
                value={categoryForm.categoryName}
                onChange={(event) => setCategoryForm({ categoryName: event.target.value })}
                className="w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
              />
              <button
                type="submit"
                disabled={isCategoryLoading}
                className="rounded-xl bg-amber-300 px-4 py-2.5 font-medium text-stone-900 transition hover:bg-amber-200 disabled:cursor-not-allowed disabled:opacity-70"
              >
                {isCategoryLoading ? 'Saving...' : 'Save Category'}
              </button>
            </form>

            <div className="mt-5 flex flex-wrap gap-2">
              {categories.map((category) => (
                <span
                  key={category.id}
                  className="rounded-full border border-white/15 bg-white/5 px-3 py-1 text-xs text-stone-300"
                >
                  {category.categoryName}
                </span>
              ))}
            </div>
          </article>

          <article className="rounded-3xl border border-white/10 bg-white/[0.03] p-6">
            <div className="flex items-center justify-between gap-3">
              <div>
                <h2 className="font-headline text-2xl">{isEditingProduct ? 'Edit Product' : 'Products'}</h2>
                <p className="mt-2 text-sm text-stone-400">
                  {isEditingProduct ? 'Update product details and save changes to DB.' : 'Add product details and store in DB.'}
                </p>
              </div>
            </div>

            {isAddProductOpen ? (
              <form className="mt-4 grid gap-3" onSubmit={handleCreateProduct}>
                <input
                  type="text"
                  required
                  placeholder="Product name"
                  value={productForm.productName}
                  onChange={(event) => setProductForm((prev) => ({ ...prev, productName: event.target.value }))}
                  className="w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                />

                <textarea
                  required
                  placeholder="Description"
                  value={productForm.description}
                  onChange={(event) => setProductForm((prev) => ({ ...prev, description: event.target.value }))}
                  className="min-h-24 w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                />

                <label className="space-y-2 text-sm text-stone-300">
                  <span>Product image upload</span>
                  <input
                    type="file"
                    accept="image/*"
                    required={!isEditingProduct && !productForm.productImage}
                    onChange={handleProductImageChange}
                    className="w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none file:mr-4 file:rounded-lg file:border-0 file:bg-amber-300 file:px-4 file:py-2 file:font-medium file:text-stone-900 hover:file:bg-amber-200"
                  />
                  {productForm.productImageName ? (
                    <p className="text-xs text-stone-400">Selected file: {productForm.productImageName}</p>
                  ) : null}
                </label>

                {productForm.productImage ? (
                  <div className="overflow-hidden rounded-2xl border border-white/10 bg-stone-900/60">
                    <img
                      src={productForm.productImage}
                      alt="Selected product preview"
                      className="h-48 w-full object-contain bg-black/40"
                    />
                  </div>
                ) : null}

                <div className="grid gap-3 sm:grid-cols-2">
                  <input
                    type="number"
                    required
                    min="1"
                    step="0.01"
                    placeholder="Price"
                    value={productForm.price}
                    onChange={(event) => setProductForm((prev) => ({ ...prev, price: event.target.value }))}
                    className="w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                  />
                  <input
                    type="number"
                    required
                    min="1"
                    placeholder="Stock quantity"
                    value={productForm.stockQuantity}
                    onChange={(event) => setProductForm((prev) => ({ ...prev, stockQuantity: event.target.value }))}
                    className="w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                  />
                </div>

                <select
                  required
                  value={productForm.categoryId}
                  onChange={(event) => setProductForm((prev) => ({ ...prev, categoryId: event.target.value }))}
                  className="w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none"
                >
                  <option value="">Select category</option>
                  {categories.map((category) => (
                    <option key={category.id} value={category.id}>
                      {category.categoryName}
                    </option>
                  ))}
                </select>

                <input
                  type="datetime-local"
                  value={productForm.createdAt}
                  onChange={(event) => setProductForm((prev) => ({ ...prev, createdAt: event.target.value }))}
                  className="w-full rounded-xl border border-white/15 bg-stone-950 px-3 py-2 text-stone-100 outline-none focus:border-amber-300/60"
                />

                <button
                  type="submit"
                  disabled={isProductLoading}
                  className="rounded-xl bg-amber-300 px-4 py-2.5 font-medium text-stone-900 transition hover:bg-amber-200 disabled:cursor-not-allowed disabled:opacity-70"
                >
                  {isProductLoading ? (isEditingProduct ? 'Updating product...' : 'Saving product...') : isEditingProduct ? 'Update Product' : 'Store Product'}
                </button>

                {isEditingProduct ? (
                  <button
                    type="button"
                    onClick={() => {
                      setEditingProductId(null)
                      setProductForm({
                        productName: '',
                        description: '',
                        productImage: '',
                        productImageName: '',
                        price: '',
                        stockQuantity: '',
                        categoryId: '',
                        createdAt: '',
                      })
                      navigateTo('/vendor')
                    }}
                    className="rounded-xl border border-white/20 px-4 py-2 text-sm transition hover:bg-white/10"
                  >
                    Cancel Edit
                  </button>
                ) : null}
              </form>
            ) : null}

            {vendorError ? (
              <p className="mt-4 rounded-xl border border-rose-300/30 bg-rose-300/10 px-4 py-3 text-sm text-rose-100">
                {vendorError}
              </p>
            ) : null}

            {vendorNotice ? (
              <p className="mt-4 rounded-xl border border-emerald-300/30 bg-emerald-300/10 px-4 py-3 text-sm text-emerald-100">
                {vendorNotice}
              </p>
            ) : null}
          </article>
        </section>

        <section className="mt-8 rounded-3xl border border-white/10 bg-white/[0.03] p-6">
          <h2 className="font-headline text-2xl">Stored Products</h2>
          <p className="mt-2 text-sm text-stone-400">Products currently saved in DB for this vendor account.</p>

          {isVendorLoading ? <p className="mt-4 text-stone-300">Loading vendor data...</p> : null}

          {!isVendorLoading && vendorProducts.length === 0 ? (
            <p className="mt-4 rounded-xl border border-white/10 bg-stone-900/60 px-4 py-4 text-sm text-stone-300">
              No products yet.
            </p>
          ) : null}

          <div className="mt-4 grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {vendorProducts.map((product) => (
              <article
                key={product.id}
                onClick={() => handleEditVendorProduct(product)}
                className="cursor-pointer overflow-hidden rounded-2xl border border-white/10 bg-stone-900/70 transition hover:border-amber-300/50 hover:bg-stone-900"
              >
                <img
                  src={product.productImage || heroImg}
                  alt={product.productName}
                  onError={(event) => {
                    event.currentTarget.src = heroImg
                  }}
                  className="h-44 w-full object-cover"
                />
                <div className="space-y-2 p-4">
                  <p className="font-headline text-lg text-stone-100">{product.productName}</p>
                  <p className="line-clamp-2 text-sm text-stone-300">{product.description}</p>
                  <p className="text-sm text-emerald-200">INR {Number(product.price ?? 0).toLocaleString('en-IN')}</p>
                  <p className="text-xs text-stone-400">Stock: {product.stockQuantity}</p>
                  <p className="text-xs text-stone-500">Category ID: {product.categoryId}</p>
                  <p className="text-xs text-amber-200/90">Click to edit this product</p>
                </div>
              </article>
            ))}
          </div>
        </section>
      </main>
    </div>
  )
}

export default App
