import React, { useEffect, useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import Sheet from '../components/Sheet.jsx';
import { api } from '../api/client.js';
import { fmtVND } from '../utils/format.js';
import { Icon, BtnPrimary, BtnGhost } from './Ui.jsx';

/**
 * Modal thanh toán chuyển khoản bằng mã QR.
 *
 * Dùng ở hai chỗ: ngay sau khi đặt đơn chuyển khoản (Checkout), và khi khách mở
 * lại chi tiết đơn còn chưa trả tiền (MyOrders). Vì vậy component tự gọi API lấy
 * thông tin thay vì nhận từ nơi gọi — hai nơi không phải truyền cùng một bộ dữ liệu.
 *
 * Ba trạng thái khách thấy:
 *   1. Chưa chuyển  -> hiện QR + hướng dẫn + nút "Tôi đã chuyển khoản"
 *   2. Đã khai báo  -> hiện "đang chờ cửa hàng đối soát", không hiện lại nút
 *   3. Đã thanh toán-> hiện xác nhận kèm người/thời điểm xác nhận
 *
 * Ngân hàng chưa được cấu hình thì không hiện QR bịa, chỉ báo "Đang cập nhật".
 */
export default function BankTransferModal({ open, orderId, onClose, onStatusChange }) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [claiming, setClaiming] = useState(false);
  const [copied, setCopied] = useState('');

  useEffect(() => {
    if (!open || !orderId) return;
    let alive = true;
    setLoading(true);
    setError('');
    api.getOrderPayment(orderId)
      .then(res => { if (alive) setData(res); })
      .catch(err => { if (alive) setError(err.message); })
      .finally(() => { if (alive) setLoading(false); });
    return () => { alive = false; };
  }, [open, orderId]);

  async function copy(text, key) {
    try {
      await navigator.clipboard.writeText(text);
      setCopied(key);
      setTimeout(() => setCopied(''), 1800);
    } catch {
      // Trình duyệt chặn clipboard (http, hoặc người dùng từ chối): để khách tự bôi đen.
      setCopied('');
    }
  }

  async function claim() {
    setClaiming(true);
    setError('');
    try {
      const res = await api.claimTransferred(orderId);
      setData(res);
      if (onStatusChange) onStatusChange(res);
    } catch (err) {
      setError(err.message);
    } finally {
      setClaiming(false);
    }
  }

  const paid = data?.paymentStatus === 'PAID';
  const claimed = data?.paymentStatus === 'AWAITING_VERIFICATION';

  return (
    <Sheet
      open={open}
      title="Chuyển khoản ngân hàng"
      onClose={onClose}
      footer={
        <div className="flex items-center gap-3">
          <BtnGhost onClick={onClose} className="flex-1">Đóng</BtnGhost>
          {!paid && !claimed && (
            <BtnPrimary onClick={claim} disabled={claiming || loading || !data?.configured} className="flex-1">
              {claiming ? 'Đang gửi...' : 'Tôi đã chuyển khoản'}
            </BtnPrimary>
          )}
        </div>
      }
    >
      {loading && <p className="text-sm text-ink-faint">Đang tải thông tin thanh toán...</p>}

      {error && (
        <div className="flex items-start gap-2 rounded-control border border-rose-200 bg-rose-50 text-danger p-3 text-sm">
          <Icon name="WarningCircle" size={18} className="mt-0.5 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {data && !data.configured && (
        <div className="rounded-control border border-warning/30 bg-warning-bg p-4 text-sm text-ink-soft">
          <p className="font-semibold text-ink mb-1">Đang cập nhật</p>
          <p>
            Cửa hàng chưa cấu hình tài khoản nhận chuyển khoản. Vui lòng liên hệ cửa hàng
            để được hướng dẫn thanh toán, hoặc chọn thanh toán khi nhận hàng.
          </p>
        </div>
      )}

      {data && data.configured && (
        <div className="space-y-4">
          {paid ? (
            <div className="rounded-control border border-success/30 bg-forest-50 p-4">
              <p className="font-bold text-forest-800 inline-flex items-center gap-2">
                <Icon name="CheckCircle" size={18} />
                Đã nhận được thanh toán
              </p>
              <p className="text-xs text-ink-soft mt-1">
                Xác nhận bởi {data.paidBy || 'cửa hàng'}
                {data.paidAt ? ` · ${new Date(data.paidAt).toLocaleString('vi-VN')}` : ''}
              </p>
            </div>
          ) : claimed ? (
            <div className="rounded-control border border-warning/30 bg-warning-bg p-4">
              <p className="font-bold text-ink inline-flex items-center gap-2">
                <Icon name="Clock" size={18} />
                Đang chờ cửa hàng đối soát
              </p>
              <p className="text-xs text-ink-soft mt-1">
                Bạn đã báo chuyển khoản lúc{' '}
                {data.paymentClaimedAt ? new Date(data.paymentClaimedAt).toLocaleString('vi-VN') : '—'}.
                Cửa hàng sẽ kiểm tra sao kê và xác nhận trong thời gian sớm nhất.
              </p>
            </div>
          ) : (
            <div className="flex flex-col items-center gap-3">
              <div className="bg-white p-3 rounded-control border border-line">
                <QRCodeSVG value={data.qrPayload} size={190} level="M" includeMargin={false} />
              </div>
              <p className="text-xs text-ink-faint text-center max-w-xs">
                Mở ứng dụng ngân hàng và quét mã này. Số tiền và nội dung đã điền sẵn.
              </p>
            </div>
          )}

          <div className="rounded-control border border-line divide-y divide-line">
            <Row label="Ngân hàng" value={data.bankName} />
            <Row label="Số tài khoản" value={data.accountNo} onCopy={() => copy(data.accountNo, 'acc')}
                 copied={copied === 'acc'} mono />
            <Row label="Chủ tài khoản" value={data.accountName} />
            <Row label="Số tiền" value={`${fmtVND(data.amount)} ₫`} onCopy={() => copy(String(data.amount), 'amt')}
                 copied={copied === 'amt'} strong />
            <Row label="Nội dung" value={data.content} onCopy={() => copy(data.content, 'ct')}
                 copied={copied === 'ct'} mono />
          </div>

          {!paid && !claimed && (
            <div className="rounded-control bg-bone-100 p-3 text-xs text-ink-soft space-y-1.5">
              <p className="font-semibold text-ink">Cách thanh toán</p>
              <p>1. Quét mã QR hoặc chuyển khoản thủ công theo thông tin trên.</p>
              <p>2. Giữ nguyên nội dung chuyển khoản để cửa hàng đối soát đúng đơn.</p>
              <p>3. Chuyển xong bấm “Tôi đã chuyển khoản”.</p>
            </div>
          )}

          {!paid && !claimed && data.expiresAt && (
            <p className="text-xs text-ink-faint inline-flex items-center gap-1.5">
              <Icon name="Clock" size={14} />
              Vui lòng thanh toán trước {new Date(data.expiresAt).toLocaleString('vi-VN')}
            </p>
          )}

          {paid && (
            <p className="text-xs text-ink-faint">
              Đơn {data.orderCode} đã được ghi nhận thanh toán.
            </p>
          )}
        </div>
      )}
    </Sheet>
  );
}

function Row({ label, value, onCopy, copied, mono, strong }) {
  return (
    <div className="flex items-center justify-between gap-3 px-3 py-2.5">
      <span className="text-xs text-ink-faint shrink-0">{label}</span>
      <span className="flex items-center gap-2 min-w-0">
        <span className={`text-sm ${strong ? 'font-extrabold' : 'font-semibold'} text-ink truncate ${mono ? 'font-mono' : ''}`}>
          {value || '—'}
        </span>
        {onCopy && value && (
          <button
            type="button"
            onClick={onCopy}
            className="shrink-0 text-ink-faint hover:text-forest-700 transition-colors"
            aria-label={`Sao chép ${label}`}
            title={copied ? 'Đã sao chép' : 'Sao chép'}
          >
            <Icon name={copied ? 'Check' : 'Copy'} size={15} />
          </button>
        )}
      </span>
    </div>
  );
}
