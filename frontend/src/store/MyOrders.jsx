import React, { useEffect, useState } from 'react';
import { api } from '../api/client.js';
import StatusBadge from '../components/StatusBadge.jsx';
import Modal from '../components/Modal.jsx';
import { fmtVND, fmtDateTime } from '../utils/format.js';
import { Icon, PageHeading, EmptyState, BtnPrimary, BtnGhost } from './Ui.jsx';
import BankTransferModal from './BankTransferModal.jsx';
import CancelOrderModal from './CancelOrderModal.jsx';
import OrderTracking from './OrderTracking.jsx';
import ShipmentInfo from './ShipmentInfo.jsx';

const FILTERS = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ xác nhận' },
  { value: 'CONFIRMED', label: 'Đã xác nhận' },
  { value: 'SHIPPING', label: 'Đang giao' },
  { value: 'DELIVERED', label: 'Đã giao' },
  { value: 'CANCELLED', label: 'Đã huỷ' }
];

export default function MyOrders() {
  const [orders, setOrders] = useState([]);
  const [filter, setFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [detail, setDetail] = useState(null);
  const [qrOpen, setQrOpen] = useState(false);
  const [cancelOpen, setCancelOpen] = useState(false);
  const [toast, setToast] = useState('');
  const [tracking, setTracking] = useState(null);
  const [trackingLoading, setTrackingLoading] = useState(false);
  const [trackingError, setTrackingError] = useState('');

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(''), 4000);
    return () => clearTimeout(t);
  }, [toast]);

  useEffect(() => {
    load();
  }, [filter]);

  async function load() {
    try {
      setError('');
      setLoading(true);
      const data = await api.getOrders(filter);
      setOrders(data);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  /** Nap lai mot don sau khi trang thai doi (vd vua khai bao chuyen khoan). */
  async function refreshDetail(id) {
    try {
      const data = await api.getOrder(id);
      setDetail(data);
    } catch {
      /* giu nguyen du lieu dang hien, khong lam phien khach */
    }
  }

  async function openDetail(order) {
    try {
      const data = await api.getOrder(order.id);
      setDetail(data);
      loadTracking(order.id);
    } catch (err) {
      setError(err.message);
    }
  }

  /**
   * Nạp dữ liệu bản đồ theo dõi.
   *
   * Tách khỏi `openDetail` và không chặn hiển thị: bản đồ có thể phải chờ dịch vụ
   * dẫn đường bên ngoài vài giây, trong khi chi tiết đơn phải hiện ngay.
   */
  async function loadTracking(id) {
    setTracking(null);
    setTrackingError('');
    setTrackingLoading(true);
    try {
      setTracking(await api.getOrderTracking(id));
    } catch (err) {
      setTrackingError(err.message);
    } finally {
      setTrackingLoading(false);
    }
  }

  /**
   * Nạp lại dữ liệu theo dõi khi đơn đang giao (dùng cho polling).
   *
   * Không bật cờ loading: bản đồ đang hiện phải đứng yên, chỉ marker di chuyển.
   * Bật loading sẽ làm cả khối nhấp nháy 10 giây một lần.
   *
   * Đơn rời "Đang giao" là do tiến trình nền của server, không phải do khách bấm
   * gì — nên phải tự phát hiện. Thấy trạng thái đổi thì nạp lại cả chi tiết đơn và
   * danh sách, để nhãn trạng thái và bộ lọc không nói sai sự thật.
   */
  async function refreshTracking() {
    if (!detail) return;
    const view = await api.getOrderTracking(detail.id);
    setTracking(view);
    if (view.status && view.status !== detail.status) {
      setDetail((cur) => (cur && cur.id === detail.id ? { ...cur, status: view.status } : cur));
      api.getOrder(detail.id)
        .then((fresh) => setDetail((cur) => (cur && cur.id === fresh.id ? fresh : cur)))
        .catch(() => { /* giữ trạng thái vừa cập nhật */ });
      load();
      if (view.status === 'DELIVERED') {
        setToast('Đơn hàng đã được giao thành công.');
      }
    }
  }

  async function pickDeliveryPoint(point) {
    if (!detail) return;
    try {
      const view = await api.setDeliveryPoint(detail.id, point.lat, point.lng, detail.customer?.address);
      setTracking(view);
      setToast('Đã lưu vị trí giao hàng.');
    } catch (err) {
      setToast(err.message);
    }
  }

  const activeCount = orders.filter(o => o.status === 'PENDING').length;

  return (
    <div className="space-y-6">
      <PageHeading
        title="Đơn hàng của tôi"
        sub={orders.length > 0 ? `${orders.length} đơn hàng${activeCount > 0 ? ` · ${activeCount} đang chờ xác nhận` : ''}` : undefined}
      />

      {/* Filter */}
      <div className="bg-surface-raised rounded-card border border-line p-4">
        <div className="flex items-center gap-2 overflow-x-auto no-scrollbar" role="group" aria-label="Lọc đơn hàng theo trạng thái">
          {FILTERS.map(f => (
            <button
              key={f.value}
              onClick={() => setFilter(f.value)}
              aria-pressed={filter === f.value}
              className={`px-3.5 py-2 rounded-full text-xs font-bold whitespace-nowrap transition-all ${filter === f.value ? 'bg-forest-800 text-bone-50 shadow-lift' : 'bg-bone-100 text-ink-soft hover:bg-bone-200'}`}
            >
              {f.label}
            </button>
          ))}
        </div>
      </div>

      {error && <div className="flex items-center gap-2 rounded-control border border-rose-200 bg-rose-50 text-danger p-4 text-sm">
        <Icon name="WarningCircle" size={18} />{error}
      </div>}

      <div className="bg-surface-raised rounded-card border border-line overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="bg-bone-100/60 text-ink-soft text-left">
                <th className="px-4 py-3 font-semibold">Mã đơn</th>
                <th className="px-4 py-3 font-semibold">Sản phẩm</th>
                <th className="px-4 py-3 font-semibold text-right">Tổng tiền</th>
                <th className="px-4 py-3 font-semibold">Trạng thái</th>
                <th className="px-4 py-3 font-semibold">Ngày đặt</th>
                <th className="px-4 py-3 font-semibold text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {orders.map(o => {
                const itemCount = (o.items || []).reduce((s, it) => s + it.quantity, 0);
                const itemNames = (o.items || []).slice(0, 2).map(it => it.productName).join(', ');
                return (
                  <tr key={o.id} className="hairline hover:bg-bone-50/60">
                    <td className="px-4 py-3 font-mono text-xs font-semibold text-ink tabular">{o.orderCode}</td>
                    <td className="px-4 py-3 text-ink-soft max-w-[240px]">
                      <span className="block truncate">{itemNames || '-'}</span>
                      <span className="text-xs text-ink-faint">{itemCount} sản phẩm</span>
                    </td>
                    <td className="px-4 py-3 text-right font-bold text-ink tabular">{fmtVND(o.totalAmount)} ₫</td>
                    <td className="px-4 py-3"><StatusBadge status={o.status} /></td>
                    <td className="px-4 py-3 text-ink-soft text-xs">{fmtDateTime(o.createdAt)}</td>
                    <td className="px-4 py-3">
                      <div className="flex items-center justify-end gap-2">
                        {canCancel(o) && (
                          <button
                            onClick={() => { setDetail(o); setCancelOpen(true); }}
                            className="px-3 py-1.5 rounded-control text-xs font-semibold bg-bone-100 hover:bg-rose-50 text-danger border border-line"
                          >
                            Hủy đơn
                          </button>
                        )}
                        <button
                          onClick={() => openDetail(o)}
                          className="px-3 py-1.5 rounded-control text-xs font-semibold bg-bone-100 hover:bg-bone-200 text-ink"
                        >
                          Chi tiết
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
              {!loading && orders.length === 0 && (
                <tr>
                  <td colSpan={6} className="py-6">
                    <EmptyState icon="Package" title="Chưa có đơn hàng nào" sub="Khi bạn đặt hàng, danh sách sẽ hiển thị ở đây." />
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Detail modal */}
      <Modal open={detail !== null} onClose={() => setDetail(null)} title={`Đơn hàng ${detail?.orderCode || ''}`} width="max-w-xl">
        {detail && (
          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm text-ink-faint">Giao tới</p>
                <p className="font-semibold text-ink">{detail.customer?.name}</p>
                <p className="text-xs text-ink-faint">{detail.customer?.phone} · {detail.customer?.email}</p>
                {detail.customer?.address && <p className="text-xs text-ink-faint">{detail.customer.address}</p>}
              </div>
              <StatusBadge status={detail.status} />
            </div>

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
                      <td className="py-2 text-right text-ink-soft tabular">{it.quantity}</td>
                      <td className="py-2 text-right text-ink-soft tabular">{fmtVND(it.price)}₫</td>
                      <td className="py-2 text-right font-semibold text-ink tabular">{fmtVND(it.subtotal)}₫</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="flex items-center justify-between bg-bone-100 rounded-control px-4 py-3">
              <span className="text-sm text-ink-soft">Tổng cộng</span>
              <span className="text-lg font-bold text-ink tabular">{fmtVND(detail.totalAmount)} ₫</span>
            </div>

            {detail.discountAmount > 0 && (
              <div className="flex items-center justify-between text-sm px-1">
                <span className="text-success">Giảm giá {detail.voucherCode ? `(${detail.voucherCode})` : ''}</span>
                <span className="text-success font-semibold tabular">−{fmtVND(detail.discountAmount)} ₫</span>
              </div>
            )}

            <div className="text-sm text-ink-soft flex items-center gap-1.5">
              <Icon name="Info" size={16} />
              <span>Thanh toán:</span>
              <b className="text-ink">{detail.paymentMethod === 'TRANSFER' ? 'Chuyển khoản' : 'Khi nhận hàng (COD)'}</b>
            </div>

            {/* Thanh toan chuyen khoan: mo lai ma QR khi don chua tra tien */}
            {detail.paymentMethod === 'TRANSFER' && detail.status !== 'CANCELLED' && (
              detail.paymentStatus === 'PAID' ? (
                <div className="rounded-control border border-success/30 bg-forest-50 px-3 py-2 text-sm text-forest-800 inline-flex items-center gap-2">
                  <Icon name="CheckCircle" size={16} />
                  Đã nhận được thanh toán
                </div>
              ) : (
                <button
                  type="button"
                  onClick={() => setQrOpen(true)}
                  className="w-full rounded-control border-2 border-forest-600 bg-forest-50 px-4 py-3 text-left transition-colors hover:bg-forest-100"
                >
                  <div className="text-sm font-bold text-ink inline-flex items-center gap-2">
                    <Icon name="Bank" size={18} />
                    {detail.paymentStatus === 'AWAITING_VERIFICATION'
                      ? 'Đang chờ cửa hàng đối soát chuyển khoản'
                      : 'Thanh toán bằng chuyển khoản'}
                  </div>
                  <div className="text-xs text-ink-faint mt-0.5">
                    {detail.paymentStatus === 'AWAITING_VERIFICATION'
                      ? 'Bấm để xem lại thông tin đã chuyển'
                      : 'Bấm để mở mã QR và thông tin tài khoản'}
                  </div>
                </button>
              )
            )}

            {/* Quá trình giao hàng: kho, khoảng cách, đếm ngược, mốc thời gian */}
            {tracking?.shipment && (
              <div className="hairline pt-3">
                <ShipmentInfo
                  shipment={tracking.shipment}
                  status={tracking.status}
                  orderedAt={detail.createdAt}
                />
              </div>
            )}

            {/* Theo dõi: dòng thời gian + bản đồ (chức năng 3) */}
            <OrderTracking
              tracking={tracking}
              loading={trackingLoading}
              error={trackingError}
              onPickDeliveryPoint={pickDeliveryPoint}
              onRefresh={refreshTracking}
            />

            {detail.note && (
              <div className="text-sm text-ink-soft bg-warning-bg border border-warning/20 rounded-control px-3 py-2 inline-flex items-center gap-2">
                <Icon name="NotePencil" size={16} />
                {detail.note}
              </div>
            )}

            {canCancel(detail) && (
              <div className="hairline pt-3">
                <BtnGhost onClick={() => setCancelOpen(true)} className="w-full">
                  <Icon name="XCircle" size={16} />
                  Hủy đơn hàng
                </BtnGhost>
                <p className="text-xs text-ink-faint mt-1.5 text-center">
                  Chỉ hủy được khi đơn chưa bắt đầu giao.
                </p>
              </div>
            )}

            {detail.status === 'CANCELLED' && detail.cancelReason && (
              <div className="rounded-control border border-line bg-bone-100 px-3 py-2 text-sm">
                <p className="text-xs text-ink-faint">Đã hủy</p>
                <p className="text-ink">{detail.cancelReason}</p>
                {detail.refundStatus === 'PENDING_REVIEW' && (
                  <p className="text-xs text-warning mt-1">
                    Khoản chuyển khoản của bạn đang chờ cửa hàng xử lý hoàn tiền.
                  </p>
                )}
                {detail.refundStatus === 'REFUNDED' && (
                  <p className="text-xs text-success mt-1">Đã hoàn tiền.</p>
                )}
              </div>
            )}

            <div className="text-xs text-ink-faint">Ngày đặt: {fmtDateTime(detail.createdAt)}</div>
          </div>
        )}
      </Modal>

      {toast && (
        <div
          className="fixed bottom-24 md:bottom-8 left-4 right-4 md:left-auto md:right-8 md:w-80 z-[60] rounded-card border border-success/30 bg-forest-800 text-bone-50 px-4 py-3 text-sm shadow-lg toast-enter"
          role="status"
          aria-live="polite"
        >
          <span className="inline-flex items-center gap-2">
            <Icon name="CheckCircle" size={18} weight="bold" />
            {toast}
          </span>
        </div>
      )}

      <BankTransferModal
        open={qrOpen}
        orderId={detail?.id}
        onClose={() => {
          setQrOpen(false);
          load();
          if (detail) refreshDetail(detail.id);
        }}
      />

      <CancelOrderModal
        open={cancelOpen}
        order={detail}
        onClose={() => setCancelOpen(false)}
        onDone={() => {
          setCancelOpen(false);
          setDetail(null);
          setToast('Đã hủy đơn hàng.');
          load();
        }}
        onStale={() => {
          // Đơn đã đổi trạng thái ở phía server. Nạp lại đơn và danh sách, nhưng
          // KHÔNG đóng modal: khách còn phải đọc câu giải thích vì sao không hủy
          // được. Đóng modal ngay là nuốt mất thông báo vừa hiện.
          if (detail) refreshDetail(detail.id);
          load();
        }}
      />
    </div>
  );
}

/**
 * Khách tự hủy được không.
 *
 * Server gửi kèm cờ `canCancel` đã tính sẵn — dùng nó thay vì tự đoán lại luật ở
 * đây. Chép luật sang giao diện là hai nguồn sự thật, rồi khi luật đổi thì một bên
 * quên và khách bấm nút nhận lỗi. Chỉ khi server cũ chưa trả cờ (đơn tải trước khi
 * cập nhật) mới đoán theo trạng thái.
 */
function canCancel(order) {
  if (!order) return false;
  if (typeof order.canCancel === 'boolean') return order.canCancel;
  return order.status === 'PENDING' || order.status === 'CONFIRMED';
}