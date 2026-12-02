import React, { useEffect, useMemo, useRef, useState } from 'react';
import { api } from '../api/client.js';
import { Icon } from '../store/Ui.jsx';
import Modal from '../components/Modal.jsx';
import StatusBadge, { LABELS, STYLES } from '../components/StatusBadge.jsx';
import { fmtVND, fmtDateTime } from '../utils/format.js';
import ShipmentInfo from '../store/ShipmentInfo.jsx';

const STATUS_ORDER = ['PENDING', 'CONFIRMED', 'SHIPPING', 'DELIVERED', 'CANCELLED'];

/** Trạng thái thanh toán dùng để lọc, đúng giá trị enum của backend. */
const PAYMENT_FILTERS = [
  { value: 'UNPAID', label: 'Chưa thanh toán' },
  { value: 'AWAITING_VERIFICATION', label: 'Chờ đối soát' },
  { value: 'PAID', label: 'Đã thanh toán' }
];

const PAYMENT_LABELS = {
  UNPAID: 'Chưa thanh toán',
  AWAITING_VERIFICATION: 'Chờ đối soát',
  PAID: 'Đã thanh toán'
};

/** Nhãn nhỏ cho trạng thái thanh toán, chỉ hiện với đơn chuyển khoản. */
function PaymentBadge({ status }) {
  const s = status || 'UNPAID';
  const cls = s === 'PAID'
    ? 'bg-forest-100 text-forest-800'
    : s === 'AWAITING_VERIFICATION'
      ? 'bg-warning-bg text-warning border border-warning/30'
      : 'bg-bone-100 text-ink-faint';
  return (
    <span className={`inline-block px-2 py-0.5 rounded text-[11px] font-semibold ${cls}`}>
      {PAYMENT_LABELS[s] || s}
    </span>
  );
}

/**
 * Khối đối soát chuyển khoản cho nhân viên.
 *
 * Quy tắc nghiệp vụ nằm ở backend: khách chỉ khai báo, chỉ nhân viên mới đánh dấu
 * đã nhận tiền. Ở đây không có nút nào cho phép bỏ qua bước đối soát.
 */
function PaymentReconcile({ order, onChanged, onError }) {
  const [busy, setBusy] = useState(false);
  const [rejecting, setRejecting] = useState(false);
  const [reason, setReason] = useState('');

  const status = order.paymentStatus || 'UNPAID';

  async function confirm() {
    setBusy(true);
    try {
      const updated = await api.confirmPayment(order.id);
      onChanged(updated);
    } catch (err) {
      onError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function reject() {
    if (!reason.trim()) return;
    setBusy(true);
    try {
      const updated = await api.rejectPayment(order.id, reason.trim());
      onChanged(updated);
      setRejecting(false);
      setReason('');
    } catch (err) {
      onError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="rounded-control border border-line bg-bone-100/60 p-3 space-y-2">
      <div className="flex items-center justify-between">
        <span className="text-sm font-semibold text-ink inline-flex items-center gap-1.5">
          <Icon name="Bank" size={16} />
          Đối soát chuyển khoản
        </span>
        <PaymentBadge status={status} />
      </div>

      {status === 'PAID' ? (
        <p className="text-xs text-ink-soft">
          Đã xác nhận{order.paidBy ? ` bởi ${order.paidBy}` : ''}
          {order.paidAt ? ` · ${fmtDateTime(order.paidAt)}` : ''}.
        </p>
      ) : status === 'AWAITING_VERIFICATION' ? (
        <>
          <p className="text-xs text-ink-soft">
            Khách báo đã chuyển
            {order.paymentClaimedAt ? ` lúc ${fmtDateTime(order.paymentClaimedAt)}` : ''}.
            Kiểm tra sao kê rồi xác nhận.
          </p>

          {rejecting ? (
            <div className="space-y-2">
              <label className="block text-xs font-semibold text-ink" htmlFor="reject-reason">
                Lý do chưa nhận được tiền <span className="text-danger">*</span>
              </label>
              <textarea
                id="reject-reason"
                value={reason}
                onChange={e => setReason(e.target.value.slice(0, 200))}
                rows={2}
                placeholder="VD: Chưa thấy khoản tiền trong sao kê ngày..."
                className="w-full px-2.5 py-2 rounded-control border border-line-strong bg-surface text-sm text-ink focus:ring-2 focus:ring-forest-500 focus:outline-none"
              />
              <div className="flex items-center gap-2">
                <button
                  onClick={reject}
                  disabled={busy || !reason.trim()}
                  className="px-3 py-1.5 rounded-control bg-danger text-white text-xs font-semibold disabled:opacity-50"
                >
                  {busy ? 'Đang gửi...' : 'Gửi lý do'}
                </button>
                <button
                  onClick={() => { setRejecting(false); setReason(''); }}
                  disabled={busy}
                  className="px-3 py-1.5 rounded-control bg-bone-200 text-ink-soft text-xs font-semibold"
                >
                  Hủy
                </button>
              </div>
            </div>
          ) : (
            <div className="flex items-center gap-2 flex-wrap">
              <button
                onClick={confirm}
                disabled={busy}
                className="px-3 py-1.5 rounded-control bg-forest-800 hover:bg-forest-700 text-bone-50 text-xs font-bold disabled:opacity-50 inline-flex items-center gap-1.5"
              >
                <Icon name="CheckCircle" size={14} />
                Đã nhận được tiền
              </button>
              <button
                onClick={() => setRejecting(true)}
                disabled={busy}
                className="px-3 py-1.5 rounded-control bg-bone-200 text-ink-soft text-xs font-semibold disabled:opacity-50"
              >
                Chưa nhận được
              </button>
            </div>
          )}
        </>
      ) : (
        <p className="text-xs text-ink-soft">
          Khách chưa báo chuyển khoản. Khi khách báo, nút xác nhận sẽ hiện ở đây.
        </p>
      )}

      {order.paymentNote && (
        <p className="text-xs text-ink-faint">Ghi chú: {order.paymentNote}</p>
      )}
    </div>
  );
}

export default function Orders() {
  const [orders, setOrders] = useState([]);
  const [products, setProducts] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [paymentFilter, setPaymentFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const PAGE_SIZE = 100;
  const [page, setPage] = useState(0);
  const [totalOrders, setTotalOrders] = useState(0);

  // Create order
  const [createOpen, setCreateOpen] = useState(false);
  const [customerId, setCustomerId] = useState('');
  const [note, setNote] = useState('');
  const [lines, setLines] = useState([{ productId: '', quantity: 1 }]);
  const [createError, setCreateError] = useState('');
  const [saving, setSaving] = useState(false);

  // Detail
  const [detail, setDetail] = useState(null);
  const [timeline, setTimeline] = useState([]);

  // Quá trình giao hàng của đơn đang mở (khoảng cách, ETA, mốc thời gian)
  const [shipment, setShipment] = useState(null);
  const [confirming, setConfirming] = useState(false);
  const [confirmingId, setConfirmingId] = useState(null);
  const detailIdRef = useRef(null);

  useEffect(() => {
    setPage(0);
  }, [statusFilter, paymentFilter]);

  useEffect(() => {
    loadAll();
  }, [statusFilter, page, paymentFilter]);

  /**
   * Đồng bộ trạng thái đơn đang mở khi đơn đang giao.
   *
   * <p>Đơn rời "Đang giao" không phải do ai bấm trên màn hình này, mà do tiến trình
   * nền của server chuyển sang "Đã giao" khi tới giờ hẹn. Không hỏi lại thì nhân
   * viên nhìn một đơn "Đang giao" đã giao xong từ lâu.
   *
   * <p>Ba điều kiện như trang khách: đơn đang giao, tab đang được nhìn thấy, và
   * không có yêu cầu nào đang bay. Thiếu điều kiện thứ ba thì mạng chậm sẽ tạo ra
   * hàng đợi request chồng lên nhau.
   */
  useEffect(() => {
    if (!detail || detail.status !== 'SHIPPING') return undefined;
    let inFlight = false;
    const id = setInterval(async () => {
      if (document.visibilityState !== 'visible' || inFlight) return;
      inFlight = true;
      try {
        const view = await api.getOrderTracking(detail.id);
        setShipment(view.shipment || null);
        if (view.status && view.status !== detail.status) {
          const fresh = await api.getOrder(detail.id);
          setDetail(fresh);
          setTimeline(await api.getOrderTimeline(detail.id).catch(() => []));
          loadAll();
        }
      } catch {
        /* lỗi mạng tạm thời: giữ dữ liệu đang hiện, lần sau thử lại */
      } finally {
        inFlight = false;
      }
    }, 15_000);
    return () => clearInterval(id);
  }, [detail?.id, detail?.status]);

  async function loadAll() {
    try {
      setError('');
      const [o, p, c] = await Promise.all([
        // Lọc theo trạng thái thanh toán là đường riêng của server (không phân trang),
        // dùng khi nhân viên cần xem hết đơn đang chờ đối soát chuyển khoản.
        paymentFilter
          ? api.getOrdersForStaff(statusFilter, paymentFilter)
          : api.getOrders(statusFilter, page, PAGE_SIZE),
        api.getProducts(),
        api.getCustomers()
      ]);
      if (Array.isArray(o)) {
        setOrders(o);
        setTotalOrders(o.length);
      } else {
        setOrders(o.orders || []);
        setTotalOrders(o.total || 0);
      }
      setProducts(p);
      setCustomers(c);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  const productMap = useMemo(() => {
    const m = {};
    products.forEach(p => { m[p.id] = p; });
    return m;
  }, [products]);

  const customerMap = useMemo(() => {
    const m = {};
    customers.forEach(c => { m[c.id] = c; });
    return m;
  }, [customers]);

  function openCreate() {
    setCustomerId('');
    setNote('');
    setLines([{ productId: '', quantity: 1 }]);
    setCreateError('');
    setCreateOpen(true);
  }

  function updateLine(i, field, value) {
    const next = [...lines];
    next[i][field] = value;
    setLines(next);
  }

  function addLine() {
    setLines([...lines, { productId: '', quantity: 1 }]);
  }

  function removeLine(i) {
    if (lines.length === 1) return;
    setLines(lines.filter((_, idx) => idx !== i));
  }

  const cartTotal = useMemo(() => {
    return lines.reduce((sum, line) => {
      const p = productMap[line.productId];
      if (!p) return sum;
      return sum + p.price * (Number(line.quantity) || 0);
    }, 0);
  }, [lines, productMap]);

  async function handleCreate(e) {
    e.preventDefault();
    setCreateError('');
    setSaving(true);
    try {
      const items = lines
        .filter(l => l.productId && Number(l.quantity) > 0)
        .map(l => ({ productId: Number(l.productId), quantity: Number(l.quantity) }));
      if (!customerId) throw new Error('Vui lòng chọn khách hàng');
      if (items.length === 0) throw new Error('Đơn hàng phải có ít nhất 1 sản phẩm');
      await api.createOrder({ customerId: Number(customerId), note: note || null, items });
      setCreateOpen(false);
      loadAll();
    } catch (err) {
      setCreateError(err.message);
    } finally {
      setSaving(false);
    }
  }

  /**
   * Nạp dữ liệu theo dõi của đơn đang mở.
   *
   * <p>Tách khỏi `openDetail` và không chặn hiển thị: chi tiết đơn phải hiện ngay,
   * còn khoảng cách/ETA có thể phải chờ dịch vụ dẫn đường bên ngoài.
   *
   * <p>Dùng endpoint tracking chứ không đọc các cột mới trên đơn: khoảng cách và
   * ETA ở đó là bản server đã diễn giải (nhãn nguồn, số giây còn lại, tiến độ), nên
   * giao diện không phải tự đoán lại ý nghĩa của từng cột.
   */
  async function loadShipment(id) {
    setShipment(null);
    if (id == null) return;
    try {
      const view = await api.getOrderTracking(id);
      // Đơn đã đóng modal trong lúc chờ: bỏ kết quả, đừng ghi đè đơn khác.
      if (detailIdRef.current !== id) return;
      setShipment(view.shipment || null);
    } catch {
      /* không có dữ liệu giao hàng thì khối này tự ẩn, không làm hỏng chi tiết đơn */
    }
  }

  async function openDetail(order) {
    try {
      detailIdRef.current = order.id;
      const data = await api.getOrder(order.id);
      const tl = await api.getOrderTimeline(order.id).catch(() => []);
      setDetail(data);
      setTimeline(tl);
      loadShipment(order.id);
    } catch (err) {
      setError(err.message);
    }
  }

  function closeDetail() {
    detailIdRef.current = null;
    setDetail(null);
    setTimeline([]);
    setShipment(null);
  }

  /**
   * Nhân viên xác nhận đơn.
   *
   * <p>Chỉ gửi đúng một yêu cầu. Server tự chuyển đơn sang "Đang giao" và hẹn giờ
   * tự hoàn tất trong cùng một giao dịch, nên gọi thêm một lệnh đổi trạng thái nữa
   * là sai — nó sẽ ghi đè mốc giờ mà server vừa tính.
   *
   * <p>Đơn đã được xác nhận trước đó (kể cả bởi máy khác) trả 409: nạp lại dữ liệu
   * thật thay vì hiện trạng thái cũ đã lỗi thời.
   */
  async function handleConfirm() {
    if (!detail || confirming) return;
    setConfirming(true);
    try {
      setError('');
      const updated = await api.confirmOrder(detail.id);
      setDetail(updated);
      const tl = await api.getOrderTimeline(detail.id).catch(() => []);
      setTimeline(tl);
      loadShipment(detail.id);
      loadAll();
    } catch (err) {
      setError(err.message);
      // Trạng thái trên màn hình đã cũ: đọc lại đơn để nhân viên thấy đúng sự thật.
      if (detail) {
        try {
          setDetail(await api.getOrder(detail.id));
          setTimeline(await api.getOrderTimeline(detail.id).catch(() => []));
          loadShipment(detail.id);
        } catch {
          /* giữ nguyên dữ liệu đang hiện */
        }
      }
      loadAll();
    } finally {
      setConfirming(false);
    }
  }

  /**
   * Xác nhận nhanh từ danh sách, không cần mở chi tiết.
   *
   * <p>Cùng một đường với nút trong chi tiết (`api.confirmOrder`) để chỉ có một
   * luồng xác nhận. Đơn đã được xác nhận ở nơi khác thì server trả 409 và danh sách
   * được nạp lại, nên nút biến mất thay vì bấm lại lần nữa.
   */
  async function confirmFromList(order) {
    if (confirmingId != null) return;
    setConfirmingId(order.id);
    try {
      setError('');
      await api.confirmOrder(order.id);
      await loadAll();
    } catch (err) {
      setError(err.message);
      loadAll();
    } finally {
      setConfirmingId(null);
    }
  }

  async function handleStatusChange(newStatus) {
    if (!detail) return;
    try {
      const updated = await api.updateOrderStatus(detail.id, newStatus);
      setDetail(updated);
      setTimeline(await api.getOrderTimeline(detail.id).catch(() => []));
      loadShipment(detail.id);
      loadAll();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleDelete(order) {
    if (!window.confirm(`Xoá đơn hàng ${order.orderCode}?`)) return;
    try {
      setError('');
      await api.deleteOrder(order.id);
      loadAll();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between flex-wrap gap-3">
        <div>
          <h1 className="display text-2xl text-ink">Quản lý đơn hàng</h1>
          <p className="text-sm text-ink-soft mt-1">{totalOrders} đơn hàng</p>
        </div>
        <div className="flex items-center gap-2">
          <a
            href={api.exportUrl('orders')}
            className="bg-forest-800 hover:bg-forest-950 text-bone-50 px-4 py-2.5 rounded-card font-semibold text-sm shadow-sm transition-colors"
          >
            <Icon name="Tag" size={16} />
            Xuất CSV
          </a>
          <button
            onClick={openCreate}
            className="bg-forest-800 hover:bg-forest-700 text-bone-50 px-4 py-2.5 rounded-card font-semibold text-sm shadow-sm transition-colors"
          >
            + Tạo đơn hàng
          </button>
        </div>
      </div>

      {/* Filter */}
      <div className="bg-surface-raised rounded-card border border-line p-4 shadow-sm">
        <div className="flex items-center gap-2 flex-wrap">
          <span className="text-sm text-ink-soft font-medium mr-1">Lọc:</span>
          <button
            onClick={() => setStatusFilter('')}
            className={`px-3 py-1.5 rounded-control text-xs font-semibold transition-colors ${!statusFilter ? 'bg-forest-800 text-bone-50' : 'bg-bone-100 text-ink-soft hover:bg-bone-200'}`}
          >
            Tất cả
          </button>
          {STATUS_ORDER.map(s => (
            <button
              key={s}
              onClick={() => setStatusFilter(s)}
              className={`px-3 py-1.5 rounded-control text-xs font-semibold transition-colors ${statusFilter === s ? 'bg-forest-800 text-bone-50' : 'bg-bone-100 text-ink-soft hover:bg-bone-200'}`}
            >
              {LABELS[s]}
            </button>
          ))}
        </div>

        {/* Lọc theo thanh toán: nhân viên cần thấy ngay đơn nào đang chờ đối soát */}
        <div className="flex items-center gap-2 flex-wrap mt-3 pt-3 border-t border-line">
          <span className="text-sm text-ink-soft font-medium mr-1">Thanh toán:</span>
          <button
            onClick={() => setPaymentFilter('')}
            className={`px-3 py-1.5 rounded-control text-xs font-semibold transition-colors ${!paymentFilter ? 'bg-forest-800 text-bone-50' : 'bg-bone-100 text-ink-soft hover:bg-bone-200'}`}
          >
            Tất cả
          </button>
          {PAYMENT_FILTERS.map(p => (
            <button
              key={p.value}
              onClick={() => setPaymentFilter(p.value)}
              className={`px-3 py-1.5 rounded-control text-xs font-semibold transition-colors ${paymentFilter === p.value ? 'bg-forest-800 text-bone-50' : 'bg-bone-100 text-ink-soft hover:bg-bone-200'}`}
            >
              {p.label}
            </button>
          ))}
        </div>
      </div>

      {error && <div className="bg-rose-50 border border-rose-200 text-danger rounded-card p-4 text-sm">{error}</div>}

      {/* Orders table */}
      <div className="bg-surface-raised rounded-card border border-line shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="bg-bone-100/60 text-ink-soft text-left">
                <th className="px-4 py-3 font-semibold">Mã đơn</th>
                <th className="px-4 py-3 font-semibold">Khách hàng</th>
                <th className="px-4 py-3 font-semibold">Sản phẩm</th>
                <th className="px-4 py-3 font-semibold text-right">Tổng tiền</th>
                <th className="px-4 py-3 font-semibold">Trạng thái</th>
                <th className="px-4 py-3 font-semibold">Ngày tạo</th>
                <th className="px-4 py-3 font-semibold text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {orders.map(o => {
                const cust = o.customer;
                const itemCount = (o.items || []).reduce((s, it) => s + it.quantity, 0);
                const itemNames = (o.items || []).slice(0, 2).map(it => it.productName).join(', ');
                return (
                  <tr key={o.id} className="hairline hover:bg-bone-50/60">
                    <td className="px-4 py-3 font-mono text-xs font-semibold text-ink">{o.orderCode}</td>
                    <td className="px-4 py-3">
                      <div className="font-semibold text-ink">{cust?.name || '-'}</div>
                      <div className="text-xs text-ink-faint">{cust?.phone || cust?.email || ''}</div>
                    </td>
                    <td className="px-4 py-3 text-ink-soft max-w-[240px]">
                      <span className="block truncate">{itemNames || '-'}</span>
                      <span className="text-xs text-ink-faint">{itemCount} sản phẩm</span>
                    </td>
                    <td className="px-4 py-3 text-right font-bold text-ink">{fmtVND(o.totalAmount)} ₫</td>
                    <td className="px-4 py-3">
                  <div className="flex flex-col gap-1 items-start">
                    <StatusBadge status={o.status} />
                    {o.paymentMethod === 'TRANSFER' && (
                      <PaymentBadge status={o.paymentStatus} />
                    )}
                    {o.refundStatus === 'PENDING_REVIEW' && (
                      <span className="inline-block px-2 py-0.5 rounded text-[11px] font-semibold bg-warning-bg text-warning border border-warning/30">
                        Cần hoàn tiền
                      </span>
                    )}
                    {o.refundStatus === 'REFUNDED' && (
                      <span className="inline-block px-2 py-0.5 rounded text-[11px] font-semibold bg-forest-100 text-forest-800">
                        Đã hoàn tiền
                      </span>
                    )}
                  </div>
                </td>
                    <td className="px-4 py-3 text-ink-soft text-xs">{fmtDateTime(o.createdAt)}</td>
                    <td className="px-4 py-3">
                      <div className="flex items-center justify-end gap-2">
                        {o.status === 'PENDING' && (
                          <button
                            onClick={() => confirmFromList(o)}
                            disabled={confirmingId === o.id}
                            className="px-3 py-1.5 rounded-control text-xs font-bold bg-forest-800 hover:bg-forest-950 disabled:opacity-60 disabled:cursor-wait text-bone-50"
                          >
                            {confirmingId === o.id ? 'Đang xác nhận…' : 'Xác nhận'}
                          </button>
                        )}
                        <button
                          onClick={() => openDetail(o)}
                          className="px-3 py-1.5 rounded-control text-xs font-semibold bg-bone-100 hover:bg-bone-200 text-ink"
                        >
                          Chi tiết
                        </button>
                        <button
                          onClick={() => handleDelete(o)}
                          className="px-3 py-1.5 rounded-control text-xs font-semibold bg-rose-50 hover:bg-rose-100 text-rose-700"
                        >
                          Xoá
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
              {!loading && orders.length === 0 && (
                <tr>
                  <td colSpan={7} className="text-center text-ink-faint py-10">
                    Không có đơn hàng nào
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Pagination */}
      {totalOrders > PAGE_SIZE && (
        <div className="flex items-center justify-between gap-3 flex-wrap">
          <p className="text-sm text-ink-soft">
            Trang {page + 1} / {Math.ceil(totalOrders / PAGE_SIZE)} · {totalOrders} đơn
          </p>
          <div className="flex items-center gap-2">
            <button
              onClick={() => setPage(p => Math.max(0, p - 1))}
              disabled={page === 0}
              className="px-4 py-2 rounded-control text-sm font-semibold bg-bone-100 hover:bg-bone-200 text-ink disabled:opacity-40 disabled:cursor-not-allowed transition-colors"
            >
              ← Trước
            </button>
            <button
              onClick={() => setPage(p => p + 1)}
              disabled={(page + 1) * PAGE_SIZE >= totalOrders}
              className="px-4 py-2 rounded-control text-sm font-semibold bg-bone-100 hover:bg-bone-200 text-ink disabled:opacity-40 disabled:cursor-not-allowed transition-colors"
            >
              Sau →
            </button>
          </div>
        </div>
      )}

      {/* Create order modal */}
      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Tạo đơn hàng mới" width="max-w-2xl">
        <form onSubmit={handleCreate} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Khách hàng *</label>
              <select
                required
                value={customerId}
                onChange={e => setCustomerId(e.target.value)}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm bg-surface-raised focus:ring-2 focus:ring-forest-500 focus:outline-none"
              >
                <option value="">- Chọn khách hàng -</option>
                {customers.map(c => (
                  <option key={c.id} value={c.id}>{c.name} ({c.email})</option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Ghi chú</label>
              <input
                value={note}
                onChange={e => setNote(e.target.value)}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none"
                placeholder="VD: Giao gio hanh chinh"
              />
            </div>
          </div>

          {/* Line items */}
          <div>
            <label className="block text-sm font-semibold text-ink mb-2">Sản phẩm</label>
            <div className="space-y-2">
              {lines.map((line, i) => {
                const p = productMap[line.productId];
                return (
                  <div key={i} className="flex items-center gap-2">
                    <select
                      value={line.productId}
                      onChange={e => updateLine(i, 'productId', e.target.value)}
                      className="flex-1 px-3 py-2 border border-line-strong rounded-control text-sm bg-surface-raised focus:ring-2 focus:ring-forest-500 focus:outline-none"
                    >
                      <option value="">- Chọn sản phẩm -</option>
                      {products.map(pr => (
                        <option key={pr.id} value={pr.id} disabled={pr.stock <= 0}>
                          {pr.name} - {fmtVND(pr.price)}₫ (kho: {pr.stock})
                        </option>
                      ))}
                    </select>
                    <input
                      type="number"
                      min="1"
                      value={line.quantity}
                      onChange={e => updateLine(i, 'quantity', e.target.value)}
                      className="w-20 px-2 py-2 border border-line-strong rounded-control text-sm text-center focus:ring-2 focus:ring-forest-500 focus:outline-none"
                    />
                    {p && <span className="text-sm font-semibold text-ink w-24 text-right">{fmtVND(p.price * (Number(line.quantity) || 0))}₫</span>}
                    <button
                      type="button"
                      onClick={() => removeLine(i)}
                      disabled={lines.length === 1}
                      className="w-8 h-8 rounded-control bg-rose-50 hover:bg-rose-100 text-rose-600 text-sm disabled:opacity-30"
                      aria-label="Xoá dòng"
                    >
                      <Icon name="X" size={18} />
                    </button>
                  </div>
                );
              })}
            </div>
            <button
              type="button"
              onClick={addLine}
              className="mt-2 text-sm font-semibold text-forest-700 hover:text-amber-deep"
            >
              + Thêm sản phẩm
            </button>
          </div>

          <div className="flex items-center justify-between bg-bone-100 rounded-card px-4 py-3">
            <span className="text-sm text-ink-soft">Tổng cộng</span>
            <span className="text-lg font-bold text-ink">{fmtVND(cartTotal)} ₫</span>
          </div>

          {createError && <div className="bg-rose-50 text-rose-700 text-sm rounded-control p-3">{createError}</div>}

          <div className="flex justify-end gap-3 pt-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="px-4 py-2 rounded-control text-sm font-semibold bg-bone-100 hover:bg-bone-200 text-ink">
              Huỷ
            </button>
            <button type="submit" disabled={saving} className="px-4 py-2 rounded-control text-sm font-semibold bg-forest-800 hover:bg-forest-700 text-bone-50 disabled:opacity-50">
              {saving ? 'Đang tạo...' : 'Tạo đơn hàng'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Detail modal */}
      <Modal open={detail !== null} onClose={closeDetail} title={`Đơn hàng ${detail?.orderCode || ''}`} width="max-w-xl">
        {detail && (
          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm text-ink-soft">Khách hàng</p>
                <p className="font-semibold text-ink">{detail.customer?.name}</p>
                <p className="text-xs text-ink-faint">{detail.customer?.phone} · {detail.customer?.email}</p>
                {detail.customer?.address && <p className="text-xs text-ink-faint">{detail.customer.address}</p>}
              </div>
              <StatusBadge status={detail.status} />
            </div>

            {/* Nút xác nhận: chỉ có ở đơn đang chờ, và chỉ nhân viên bấm được.
                Bấm một lần là đơn sang "Đang giao" — server tự làm phần còn lại. */}
            {detail.status === 'PENDING' && (
              <button
                type="button"
                onClick={handleConfirm}
                disabled={confirming}
                className="w-full rounded-card bg-forest-800 hover:bg-forest-950 disabled:opacity-60 disabled:cursor-wait text-bone-50 px-4 py-3 font-bold text-sm shadow-sm transition-colors inline-flex items-center justify-center gap-2"
              >
                {confirming ? (
                  <>
                    <Icon name="ArrowClockwise" size={18} className="animate-spin" />
                    Đang xác nhận…
                  </>
                ) : (
                  <>
                    <Icon name="CheckCircle" size={18} weight="bold" />
                    XÁC NHẬN ĐƠN HÀNG
                  </>
                )}
              </button>
            )}
            {detail.status === 'PENDING' && (
              <p className="text-[11px] text-ink-faint text-center -mt-2">
                Xác nhận xong đơn tự chuyển sang “Đang giao” và tự hoàn tất khi tới giờ hẹn.
              </p>
            )}

            <div className="hairline pt-3">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-ink-faint text-xs">
                    <th className="text-left py-1 font-semibold">Sản phẩm</th>
                    <th className="text-right py-1 font-semibold">SL</th>
                    <th className="text-right py-1 font-semibold">Đơn giá</th>
                    <th className="text-right py-1 font-semibold">Thành tiền</th>
                  </tr>
                </thead>
                <tbody>
                  {(detail.items || []).map((it, i) => (
                    <tr key={i} className="hairline">
                      <td className="py-2 text-ink">{it.productName}</td>
                      <td className="py-2 text-right text-ink-soft">{it.quantity}</td>
                      <td className="py-2 text-right text-ink-soft">{fmtVND(it.price)}₫</td>
                      <td className="py-2 text-right font-semibold text-ink">{fmtVND(it.subtotal)}₫</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="flex items-center justify-between bg-bone-100 rounded-card px-4 py-3">
              <span className="text-sm text-ink-soft">Phụ thu</span>
              <span className="text-ink font-semibold">{fmtVND(detail.totalAmount + (detail.discountAmount || 0))} ₫</span>
            </div>

            {detail.discountAmount > 0 && (
              <div className="flex items-center justify-between text-sm px-1">
                <span className="text-emerald-600">Giảm giá {detail.voucherCode ? `(${detail.voucherCode})` : ''}</span>
                <span className="text-emerald-600 font-semibold">−{fmtVND(detail.discountAmount)} ₫</span>
              </div>
            )}

            <div className="flex items-center justify-between bg-bone-100 rounded-card px-4 py-3">
              <span className="text-sm text-ink-soft">Tổng cộng sau giảm</span>
              <span className="text-lg font-bold text-ink">{fmtVND(detail.totalAmount)} ₫</span>
            </div>

            <div className="text-sm text-ink-soft flex items-center gap-1">
              <span>Thanh toán:</span>
              <b className="text-ink">{detail.paymentMethod === 'TRANSFER' ? 'Chuyển khoản' : 'Khi nhận hàng (COD)'}</b>
            </div>

            {/* Đơn bị hủy: lý do là dữ liệu cửa hàng cần, không được ẩn đi */}
            {detail.status === 'CANCELLED' && (
              <div className="rounded-control border border-line bg-bone-100 p-3 space-y-1">
                <p className="text-sm font-semibold text-ink inline-flex items-center gap-1.5">
                  <Icon name="XCircle" size={16} />
                  Đơn đã hủy
                </p>
                <p className="text-sm text-ink-soft">
                  Lý do: <b className="text-ink">{detail.cancelReason || '—'}</b>
                </p>
                <p className="text-xs text-ink-faint">
                  {detail.cancelledBy ? `Bởi ${detail.cancelledBy}` : 'Người hủy: —'}
                  {detail.cancelledAt ? ` · ${fmtDateTime(detail.cancelledAt)}` : ''}
                </p>
                {detail.refundStatus === 'PENDING_REVIEW' && (
                  <p className="text-xs font-semibold text-warning bg-warning-bg border border-warning/30 rounded px-2 py-1 mt-1">
                    Cần hoàn tiền cho khách
                  </p>
                )}
                {detail.refundStatus === 'REFUNDED' && (
                  <p className="text-xs font-semibold text-success">Đã hoàn tiền</p>
                )}
              </div>
            )}

            {/* Đối soát chuyển khoản: chỉ nhân viên thấy và chỉ nhân viên bấm được */}
            {detail.paymentMethod === 'TRANSFER' && (
              <PaymentReconcile
                order={detail}
                onChanged={(updated) => { setDetail(updated); loadAll(); }}
                onError={setError}
              />
            )}

            {/* Quá trình giao hàng: kho, khoảng cách, ETA, mốc thời gian */}
            {shipment && (
              <div className="hairline pt-3">
                <p className="text-sm font-semibold text-ink mb-2">Quá trình giao hàng</p>
                <ShipmentInfo
                  shipment={shipment}
                  status={detail.status}
                  orderedAt={detail.createdAt}
                />
              </div>
            )}

            {/* Timeline */}
            <div className="hairline pt-3">
              <p className="text-sm font-semibold text-ink mb-2">Tiến trình đơn hàng</p>
              {timeline.length === 0 ? (
                <p className="text-xs text-ink-faint">Chưa có dữ liệu tiến trình</p>
              ) : (
                <div className="space-y-2">
                  {timeline.map((t, i) => {
                    const oldLabel = LABELS[t.oldStatus] || t.oldStatus;
                    const newLabel = LABELS[t.newStatus || t.status] || t.newStatus || t.status;
                    return (
                      <div key={i} className="flex items-start gap-3">
                        <span className="w-2 h-2 mt-1.5 rounded-full bg-forest-800 shrink-0" />
                        <div className="flex-1">
                          <div className="text-sm font-semibold text-ink">
                            {oldLabel ? `${oldLabel} → ${newLabel}` : newLabel}
                          </div>
                          {t.note && <div className="text-xs text-ink-faint">{t.note}</div>}
                          <div className="text-xs text-ink-faint">
                            {fmtDateTime(t.changedAt || t.createdAt)}
                            {t.changedBy || t.actorName ? ` · ${t.changedBy || t.actorName}` : ''}
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            {detail.note && (
              <div className="text-sm text-ink-soft bg-warning-bg border border-warning/20 rounded-control px-3 py-2">
                <span className="inline-flex items-center gap-1.5">
                  <Icon name="NotePencil" size={16} />
                  {detail.note}
                </span>
              </div>
            )}

            <div className="text-xs text-ink-faint">Ngày tạo: {fmtDateTime(detail.createdAt)}</div>

            {/* Status change */}
            {detail.status !== 'CANCELLED' && detail.status !== 'DELIVERED' && (
              <div>
                <p className="text-sm font-semibold text-ink mb-2">Cập nhật trạng thái</p>
                <div className="flex items-center gap-2 flex-wrap">
                  {STATUS_ORDER.filter(s => s !== detail.status).map(s => (
                    <button
                      key={s}
                      onClick={() => handleStatusChange(s)}
                      className={`px-3 py-1.5 rounded-control text-xs font-semibold transition-colors ${STYLES[s] || 'bg-bone-100 text-ink-soft'}`}
                    >
                      {LABELS[s]}
                    </button>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
