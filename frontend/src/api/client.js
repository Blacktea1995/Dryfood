const BASE = '/api';

function getToken() {
  try {
    return localStorage.getItem('df_token');
  } catch {
    return null;
  }
}

async function request(path, options = {}) {
  const token = getToken();
  const headers = {};
  if (options.body) headers['Content-Type'] = 'application/json';
  if (token) headers['Authorization'] = 'Bearer ' + token;

  const res = await fetch(BASE + path, {
    headers,
    ...options
  });

  if (res.status === 204) return null;

  const data = await res.json().catch(() => null);

  if (!res.ok) {
    const code = res.status;
    if (code === 401) {
      // Token het han / khong hop le -> xoa dang nhap
      try {
        localStorage.removeItem('df_token');
        localStorage.removeItem('df_user');
      } catch { /* ignore */ }
    }
    const msg = data?.message || data?.error || 'Yêu cầu thất bại (HTTP ' + res.status + ')';
    // Gan ma HTTP vao loi de noi goi phan biet duoc 409 (xung dot trang thai) voi
    // loi khac, va hien dung thong bao thay vi doan theo chuoi message.
    const err = new Error(msg);
    err.status = res.status;
    throw err;
  }
  return data;
}

export const api = {
  // Auth
  register: (body) => request('/auth/register', { method: 'POST', body: JSON.stringify(body) }),
  login: (body) => request('/auth/login', { method: 'POST', body: JSON.stringify(body) }),
  me: () => request('/auth/me'),
  logout: () => request('/auth/logout', { method: 'POST' }),
  updateProfile: (body) => request('/auth/me', { method: 'PUT', body: JSON.stringify(body) }),
  changePassword: (body) => request('/auth/me/password', { method: 'PUT', body: JSON.stringify(body) }),

  // Products
  getProducts: (q = '') => request('/products' + (q ? `?q=${encodeURIComponent(q)}` : '')),
  getProductsFiltered: (params = {}) => {
    const p = new URLSearchParams();
    if (params.q) p.set('q', params.q);
    if (params.category) p.set('category', params.category);
    if (params.sort) p.set('sort', params.sort);
    if (params.order) p.set('order', params.order);
    if (params.page !== undefined) p.set('page', params.page);
    if (params.size !== undefined) p.set('size', params.size);
    const qs = p.toString();
    return request('/products' + (qs ? '?' + qs : ''));
  },
  getCategories: () => request('/products/categories'),
  getProduct: (id) => request('/products/' + id),
  createProduct: (body) => request('/products', { method: 'POST', body: JSON.stringify(body) }),
  updateProduct: (id, body) => request('/products/' + id, { method: 'PUT', body: JSON.stringify(body) }),
  adjustStock: (id, delta) => request(`/products/${id}/stock?delta=${delta}`, { method: 'PUT' }),
  deleteProduct: (id) => request('/products/' + id, { method: 'DELETE' }),
  getLowStock: (threshold = 10) => request('/products/low-stock?threshold=' + threshold),

  // Customers
  getCustomers: (q = '') => request('/customers' + (q ? `?q=${encodeURIComponent(q)}` : '')),
  getCustomer: (id) => request('/customers/' + id),
  createCustomer: (body) => request('/customers', { method: 'POST', body: JSON.stringify(body) }),
  updateCustomer: (id, body) => request('/customers/' + id, { method: 'PUT', body: JSON.stringify(body) }),
  deleteCustomer: (id) => request('/customers/' + id, { method: 'DELETE' }),

  // Orders
  getOrders: (status = '', page = null, size = null) => {
    const q = [];
    if (status) q.push('status=' + status);
    if (page != null) q.push('page=' + page);
    if (size != null) q.push('size=' + size);
    return request('/orders' + (q.length ? '?' + q.join('&') : ''));
  },
  /** Danh sach don cho man hinh quan ly, loc duoc theo trang thai thanh toan. */
  getOrdersForStaff: (status, paymentStatus) => {
    const q = [];
    if (status) q.push('status=' + status);
    if (paymentStatus) q.push('paymentStatus=' + paymentStatus);
    return request('/orders' + (q.length ? '?' + q.join('&') : ''));
  },
  getOrder: (id) => request('/orders/' + id),
  getOrderTimeline: (id) => request('/orders/' + id + '/timeline'),

  /** Dữ liệu bản đồ theo dõi đơn: kho, điểm giao, vị trí shipper, tuyến đường. */
  getOrderTracking: (id) => request('/orders/' + id + '/tracking'),

  /** Khách tự ghim toạ độ điểm giao khi địa chỉ không tự geocode được. */
  setDeliveryPoint: (id, lat, lng, address) => request('/orders/' + id + '/delivery-point', {
    method: 'POST',
    body: JSON.stringify({ lat, lng, address })
  }),

  /** Nhân viên cập nhật vị trí người giao hàng. */
  updateShipperLocation: (id, body) => request('/orders/' + id + '/shipper-location', {
    method: 'POST',
    body: JSON.stringify(body)
  }),
  createOrder: (body) => request('/orders', { method: 'POST', body: JSON.stringify(body) }),

  /**
   * Thong tin chuyen khoan cua don: so tai khoan, so tien, noi dung, chuoi QR.
   * Chi chu don goi duoc - server tra 403 neu khong phai.
   */
  getOrderPayment: (id) => request('/orders/' + id + '/payment'),

  /** Khach khai da chuyen khoan. Chi doi sang "cho doi soat", khong phai "da tra". */
  claimTransferred: (id) => request('/orders/' + id + '/payment-claim', { method: 'POST', body: '{}' }),

  /** Nhan vien xac nhan tien da ve. */
  confirmPayment: (id, note) => request('/orders/' + id + '/payment-confirm', {
    method: 'POST',
    body: JSON.stringify({ note: note || null })
  }),

  /** Nhan vien khong thay khoan tien: tra don ve chua thanh toan, bat buoc co ly do. */
  rejectPayment: (id, reason) => request('/orders/' + id + '/payment-reject', {
    method: 'POST',
    body: JSON.stringify({ reason })
  }),

  /**
   * Nhan vien xac nhan don hang.
   *
   * Server tu chuyen don sang "Dang giao" va hen gio tu hoan tat, nen goi diem
   * nay xong giao dien khong duoc gui them mot lenh doi trang thai nao nua.
   * Don da duoc xac nhan truoc do tra 409 kem trang thai hien tai.
   */
  confirmOrder: (id) => request('/orders/' + id + '/confirm', { method: 'POST' }),

  /** Khach tu huy don cua minh (chi khi don chua bat dau giao). */
  cancelOrder: (id, reason, note) => request('/orders/' + id + '/cancel', {
    method: 'POST',
    body: JSON.stringify({ reason, note: note || null })
  }),
  updateOrderStatus: (id, status, note) => request('/orders/' + id + '/status', { method: 'PUT', body: JSON.stringify({ status, note }) }),
  deleteOrder: (id) => request('/orders/' + id, { method: 'DELETE' }),

  // Dashboard
  getDashboardSummary: () => request('/dashboard/summary'),
  getRevenue7Days: () => request('/dashboard/revenue-last-7-days'),
  getTopProducts: () => request('/dashboard/top-products'),
  getOrdersByStatus: () => request('/dashboard/orders-by-status'),
  getInventoryLow: () => request('/dashboard/inventory-low'),

  // Vouchers
  getVouchers: () => request('/vouchers'),
  createVoucher: (body) => request('/vouchers', { method: 'POST', body: JSON.stringify(body) }),
  updateVoucher: (id, body) => request('/vouchers/' + id, { method: 'PUT', body: JSON.stringify(body) }),
  deleteVoucher: (id) => request('/vouchers/' + id, { method: 'DELETE' }),
  previewVoucher: (code, orderTotal) => request(`/vouchers/discount?code=${encodeURIComponent(code)}&orderTotal=${orderTotal}`),

  /**
   * Goi y ma giam gia cho gio hien tai: hai nhom "Danh rieng cho ban" va
   * "Khuyen mai chung". Cong khai - chua dang nhap van goi duoc (chi thay ma chung).
   */
  suggestVouchers: (orderTotal, paymentMethod) => {
    const params = new URLSearchParams({ orderTotal: String(Math.max(0, Math.round(orderTotal || 0))) });
    if (paymentMethod) params.set('paymentMethod', paymentMethod);
    return request('/vouchers/suggestions?' + params.toString());
  },

  /** Kiem tra mot ma nhap tay voi gio hien tai. Tra ve so tien giam hoac ly do. */
  validateVoucher: (code, orderTotal, paymentMethod) =>
    request('/vouchers/validate', {
      method: 'POST',
      body: JSON.stringify({ code, orderTotal, paymentMethod })
    }),

  // Policies (công khai, không cần đăng nhập)
  getReturnPolicy: () => request('/policies/return'),

  /**
   * Chuyen khoan da duoc cau hinh chua. Chi tra co/khong, khong tra so tai khoan,
   * de checkout biet co hien lua chon nay khong.
   */
  getPaymentPolicy: () => request('/policies/payment'),

  // Reviews
  getReviews: (productId) => request('/reviews?productId=' + productId),
  createReview: (body) => request('/reviews', { method: 'POST', body: JSON.stringify(body) }),

  // Analytics
  getRfmSegments: () => request('/analytics/rfm'),
  getChurnRisk: () => request('/analytics/churn'),
  getForecast: (days = 7) => request('/analytics/forecast?days=' + days),
  getDemandForecast: () => request('/analytics/demand'),
  getAnalyticsInsights: (days = 7) => request('/analytics/insights?days=' + days),
  getAnalyticsSnapshot: (days = 7) => request('/analytics/snapshot?days=' + days),
  postAnalyticsRefresh: (days = 7) => request('/analytics/refresh?days=' + days, { method: 'POST' }),
  getAnalyticsRefreshStatus: (id) => request('/analytics/refresh/' + id),
  getSegmentCustomers: (segment, page = 0, size = 10) =>
    request('/analytics/segments/' + encodeURIComponent(segment) + '/customers?page=' + page + '&size=' + size),
  exportAnalyticsCsvUrl: (days = 7) => '/api/analytics/export/csv?days=' + days,
  getRecommendations: (productId, limit = 5) => request(`/analytics/recommend?productId=${productId}&limit=${limit}`),

  // Assistant AI chat
  assistantChat: (q) => request('/assistant/chat?q=' + encodeURIComponent(q)),

  // Export
  exportUrl: (kind) => '/api/export/' + kind + '.csv'
};