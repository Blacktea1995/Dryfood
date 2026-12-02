import React, { useEffect, useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { useCart } from './CartContext.jsx';
import { api } from '../api/client.js';
import { fmtVND } from '../utils/format.js';
import { Icon, BtnPrimary, BtnGhost, CheckCircle, EmptyState } from './Ui.jsx';
import { useInfoModal } from './InfoModal.jsx';
import { applyServerReturnPolicy } from './footerContent.js';
import ReturnPolicyModal from './ReturnPolicyModal.jsx';
import VoucherPicker from './VoucherPicker.jsx';
import BankTransferModal from './BankTransferModal.jsx';

const PAYMENTS = [
  { value: 'COD', label: 'Thanh toán khi nhận', sub: 'Trả tiền khi nhận hàng (COD)', icon: 'CheckCircle' },
  { value: 'TRANSFER', label: 'Chuyển khoản', sub: 'Quét mã QR, xác nhận sau khi chuyển', icon: 'Bank' }
];

export default function Checkout() {
  const { user } = useAuth();
  const { items, total, clearCart } = useCart();
  const navigate = useNavigate();
  const infoModal = useInfoModal();
  const [phone, setPhone] = useState(user?.phone || '');
  const [address, setAddress] = useState(user?.address || '');
  const [note, setNote] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('COD');
  const [appliedVoucher, setAppliedVoucher] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [placed, setPlaced] = useState(null);

  // Chuyển khoản: chỉ hiện lựa chọn khi cửa hàng đã cấu hình tài khoản nhận tiền.
  // Chưa cấu hình thì ẩn hẳn, không hiện một số tài khoản bịa để khách chuyển tiền thật vào.
  const [bankEnabled, setBankEnabled] = useState(false);
  const [qrOpen, setQrOpen] = useState(false);
  const [qrOrderId, setQrOrderId] = useState(null);

  // Chính sách đổi trả: chặn giữa bấm "Đặt hàng" và lúc thật sự gửi đơn.
  const [policyOpen, setPolicyOpen] = useState(false);
  const [policy, setPolicy] = useState(null);
  const [policyLoading, setPolicyLoading] = useState(false);
  const [policyAccepted, setPolicyAccepted] = useState(false);

  const finalTotal = appliedVoucher ? Math.max(0, total - appliedVoucher.discount) : total;

  useEffect(() => {
    let alive = true;
    api.getPaymentPolicy()
      .then(res => {
        if (!alive) return;
        setBankEnabled(!!res?.bankTransferEnabled);
        // Đang chọn chuyển khoản mà cửa hàng chưa cấu hình -> tự quay về COD,
        // nếu không khách sẽ đặt đơn không có cách nào trả tiền.
        if (!res?.bankTransferEnabled) setPaymentMethod(m => (m === 'TRANSFER' ? 'COD' : m));
      })
      .catch(() => { if (alive) setBankEnabled(false); });
    return () => { alive = false; };
  }, []);

  if (placed) {
    return (
      <div className="max-w-lg mx-auto text-center py-16">
        <div className="mx-auto mb-5 w-16 h-16 rounded-full bg-forest-100 grid place-items-center">
          <CheckCircle size={34} className="text-forest-700" />
        </div>
        <h1 className="display text-2xl text-ink">Đặt hàng thành công!</h1>
        <p className="text-ink-soft mt-2">
          Mã đơn: <span className="font-mono font-bold text-ink tabular">{placed.orderCode}</span>
        </p>
        <p className="text-sm text-ink-faint mt-1">
          Tổng tiền: <b className="text-ink tabular">{fmtVND(placed.totalAmount)} ₫</b> · Trạng thái: <b className="text-ink">Chờ xác nhận</b>
        </p>
        {placed.paymentMethod === 'TRANSFER' && (
          <p className="mt-4 text-sm text-ink-soft">
            Đơn này thanh toán bằng chuyển khoản.{' '}
            <button
              type="button"
              onClick={() => { setQrOrderId(placed.id); setQrOpen(true); }}
              className="font-semibold text-forest-800 hover:underline"
            >
              Mở lại mã QR
            </button>
          </p>
        )}
        <div className="flex items-center justify-center gap-3 mt-8">
          <BtnGhost onClick={() => navigate('/store')}>
            <Icon name="ArrowLeft" size={16} />
            Tiếp tục mua sắm
          </BtnGhost>
          <BtnPrimary onClick={() => navigate('/store/orders')}>
            Xem đơn hàng
          </BtnPrimary>
        </div>
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <EmptyState
        icon="ShoppingCartSimple"
        title="Giỏ hàng trống"
        sub="Thêm sản phẩm vào giỏ trước khi đặt hàng nhé."
        action={
          <Link to="/store" className="inline-flex items-center gap-1.5 rounded-control bg-forest-800 hover:bg-forest-700 text-bone-50 px-5 py-2.5 text-sm font-bold transition-colors">
            <Icon name="ArrowLeft" size={16} />
            Quay lại mua sắm
          </Link>
        }
      />
    );
  }

  /**
   * Bấm "Đặt hàng": KHÔNG gửi đơn ngay. Mở modal chính sách đổi trả trước.
   * Chỉ khi khách tick đồng ý và bấm "Xác nhận đặt hàng" mới thật sự gọi API.
   */
  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    if (!policy) {
      // Nạp chính sách một lần rồi mở modal; lỗi mạng không chặn khách đặt hàng,
      // modal sẽ hiện placeholder "Đang cập nhật" từ siteConfig.
      setPolicyLoading(true);
      try {
        const res = await api.getReturnPolicy();
        setPolicy(res);
        // Đồng bộ nội dung "Chính sách đổi trả" ở footer để hai nơi không nói
        // khác nhau về cùng một chính sách.
        applyServerReturnPolicy(res);
      } catch {
        setPolicy(null);
      } finally {
        setPolicyLoading(false);
      }
    }
    setPolicyOpen(true);
  }

  /** Chỉ được gọi từ modal, sau khi khách đã tick đồng ý. */
  async function confirmOrder() {
    if (!policyAccepted) return;
    setError('');
    setSubmitting(true);
    try {
      const body = {
        note: note || null,
        paymentMethod,
        items: items.map(i => ({ productId: i.productId, quantity: i.quantity })),
        // Dia chi khach vua nhap trong form. Phai gui len, neu khong server lui ve
        // dia chi trong ho so va don bi giao sai noi.
        deliveryAddress: address?.trim() || null,
        // Cờ đồng ý chính sách đổi trả. Server từ chối (400) nếu thiếu.
        returnPolicyAccepted: true
      };
      if (appliedVoucher) body.voucherCode = appliedVoucher.code;
      const order = await api.createOrder(body);
      clearCart();
      setPolicyOpen(false);

      // Đơn chuyển khoản: mở ngay mã QR để khách trả tiền, thay vì bắt khách
      // tự tìm lại trong danh sách đơn.
      if (order.paymentMethod === 'TRANSFER') {
        setPlaced(order);
        setQrOrderId(order.id);
        setQrOpen(true);
      } else {
        setPlaced(order);
      }
    } catch (err) {
      setError(err.message);
      setPolicyOpen(false);
    } finally {
      setSubmitting(false);
    }
  }

  const inputClass = 'w-full px-3 py-2.5 rounded-control border border-line-strong bg-surface text-ink text-sm placeholder:text-ink-faint focus:ring-2 focus:ring-forest-500 focus:outline-none';
  const labelClass = 'block text-sm font-semibold text-ink mb-1.5';

  return (
    <div className="max-w-4xl mx-auto">
      <div className="mb-8">
        <h1 className="display text-2xl md:text-3xl text-ink">Xác nhận đơn hàng</h1>
        <p className="text-sm text-ink-faint mt-2">Kiểm tra thông tin giao hàng và phương thức thanh toán trước khi đặt.</p>
      </div>

      <form onSubmit={handleSubmit} className="grid grid-cols-1 lg:grid-cols-5 gap-6">
        {/* Delivery info */}
        <div className="lg:col-span-3 space-y-4">
          <div className="bg-surface-raised rounded-card border border-line p-6 space-y-4">
            <h2 className="font-extrabold text-ink inline-flex items-center gap-2">
              <Icon name="MapPin" size={18} />
              Thông tin giao hàng
            </h2>
            <div>
              <label className={labelClass}>Họ tên</label>
              <input value={user?.name || ''} disabled className={inputClass + ' bg-bone-100 text-ink-soft'} />
            </div>
            <div>
              <label className={labelClass}>Email</label>
              <input value={user?.email || ''} disabled className={inputClass + ' bg-bone-100 text-ink-soft'} />
            </div>
            <div>
              <label className={labelClass}>Số điện thoại</label>
              <input required value={phone} onChange={e => setPhone(e.target.value)} placeholder="VD: 0912345678" className={inputClass} />
            </div>
            <div>
              <label className={labelClass}>Địa chỉ giao hàng</label>
              <input required value={address} onChange={e => setAddress(e.target.value)} placeholder="VD: 12 Le Loi, Q1, TP.HCM" className={inputClass} />
            </div>
            <div>
              <label className={labelClass}>Ghi chú cho cửa hàng</label>
              <textarea value={note} onChange={e => setNote(e.target.value)} rows={2} placeholder="VD: Giao gio hanh chinh" className={inputClass} />
            </div>

            {/* Payment method */}
            <div>
              <label className={labelClass + ' mb-2'}>Phương thức thanh toán</label>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                {PAYMENTS.filter(pm => pm.value !== 'TRANSFER' || bankEnabled).map(pm => (
                  <button
                    type="button"
                    key={pm.value}
                    onClick={() => setPaymentMethod(pm.value)}
                    className={`p-4 rounded-control border-2 text-left transition-all active:scale-[0.98] ${paymentMethod === pm.value ? 'border-forest-600 bg-forest-50' : 'border-line-strong hover:border-forest-300'}`}
                    aria-pressed={paymentMethod === pm.value}
                  >
                    <div className="text-ink"><Icon name={pm.icon} size={22} /></div>
                    <div className="text-sm font-bold text-ink mt-1.5">{pm.label}</div>
                    <div className="text-xs text-ink-faint mt-0.5">{pm.sub}</div>
                  </button>
                ))}
              </div>
            </div>
          </div>
        </div>

        {/* Order */}
        <div className="lg:col-span-2">
          <div className="bg-surface-raised rounded-card border border-line p-6 space-y-4 lg:sticky lg:top-24">
            <h2 className="font-extrabold text-ink inline-flex items-center gap-2">
              <Icon name="Package" size={18} />
              Đơn hàng ({items.length} món)
            </h2>
            <div className="space-y-3 max-h-80 overflow-y-auto pr-1">
              {items.map(item => (
                <div key={item.productId} className="flex items-center gap-3">
                  <div className="flex-1 min-w-0">
                    <div className="text-sm font-semibold text-ink truncate">{item.name}</div>
                    <div className="text-xs text-ink-faint">
                      {item.quantity} × {fmtVND(item.price)} ₫
                    </div>
                  </div>
                  <div className="text-sm font-bold text-ink shrink-0 tabular">
                    {fmtVND(item.price * item.quantity)} ₫
                  </div>
                </div>
              ))}
            </div>

            <div className="hairline pt-3 flex items-center justify-between">
              <span className="text-sm text-ink-soft">Tạm tính</span>
              <span className="text-ink font-semibold tabular">{fmtVND(total)} ₫</span>
            </div>

            {appliedVoucher && (
              <div className="flex items-center justify-between">
                <span className="text-sm text-success">Giảm ({appliedVoucher.code})</span>
                <span className="text-success font-semibold tabular">−{fmtVND(appliedVoucher.discount)} ₫</span>
              </div>
            )}

            <div className="hairline pt-3 flex items-center justify-between">
              <span className="text-sm text-ink-soft">Tổng cộng</span>
              <span className="text-xl font-extrabold text-ink tabular">{fmtVND(finalTotal)} ₫</span>
            </div>

            {/* Voucher: goi y theo hang tai khoan + ma nhap tay */}
            <VoucherPicker
              orderTotal={total}
              paymentMethod={paymentMethod}
              applied={appliedVoucher}
              onApply={setAppliedVoucher}
              onRemove={() => setAppliedVoucher(null)}
              signedIn={!!user}
            />

            {error && (
              <div className="flex items-center gap-2 rounded-control border border-rose-200 bg-rose-50 text-danger p-3 text-sm">
                <Icon name="WarningCircle" size={18} />
                {error}
              </div>
            )}

            <BtnPrimary type="submit" disabled={submitting} className="w-full">
              {submitting ? 'Đang đặt hàng...' : 'Đặt hàng'}
            </BtnPrimary>
            <Link to="/store" className="block text-center text-sm text-ink-soft hover:text-forest-800 font-medium">
              ← Tiếp tục mua sắm
            </Link>
          </div>
        </div>
      </form>

      <BankTransferModal
        open={qrOpen}
        orderId={qrOrderId}
        onClose={() => setQrOpen(false)}
      />

      <ReturnPolicyModal
        open={policyOpen}
        policy={policy}
        loading={policyLoading}
        accepted={policyAccepted}
        onToggle={setPolicyAccepted}
        onClose={() => setPolicyOpen(false)}
        onConfirm={confirmOrder}
        submitting={submitting}
        onOpenFullPolicy={infoModal ? () => {
          setPolicyOpen(false);
          infoModal.open('chinh-sach-doi-tra');
        } : undefined}
      />
    </div>
  );
}