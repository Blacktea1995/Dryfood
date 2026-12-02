import React, { useEffect, useState } from 'react';
import Sheet from '../components/Sheet.jsx';
import { api } from '../api/client.js';
import { fmtVND } from '../utils/format.js';
import { Icon, BtnPrimary, BtnGhost } from './Ui.jsx';

/**
 * Danh sách lý do hủy đơn.
 *
 * PHẢI khớp từng chữ với `OrderCancellationService.CUSTOMER_REASONS` ở backend —
 * server so khớp chuỗi và trả 400 nếu không có trong danh sách, nên lệch một chữ
 * là khách không hủy được đơn. Sửa bên này thì phải sửa bên kia.
 */
const REASONS = [
  'Đổi ý, không muốn mua nữa',
  'Đặt nhầm sản phẩm',
  'Tìm được giá tốt hơn ở nơi khác',
  'Thay đổi địa chỉ hoặc thời gian nhận hàng',
  'Lý do khác'
];

const REASON_OTHER = 'Lý do khác';
const NOTE_MAX = 200;

/**
 * Modal xác nhận hủy đơn.
 *
 * Bắt khách chọn lý do chứ không hủy một cú bấm: lý do là dữ liệu cửa hàng dùng để
 * xử lý hoàn tiền và biết vì sao đơn bị bỏ. Chọn "Lý do khác" thì buộc ghi rõ.
 */
export default function CancelOrderModal({ open, order, onClose, onDone, onStale }) {
  const [reason, setReason] = useState(REASONS[0]);
  const [note, setNote] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (open) {
      setReason(REASONS[0]);
      setNote('');
      setError('');
      setSubmitting(false);
    }
  }, [open]);

  const needsNote = reason === REASON_OTHER;
  const canSubmit = !!reason && (!needsNote || note.trim().length > 0) && !submitting;

  async function submit() {
    if (!canSubmit) return;
    setSubmitting(true);
    setError('');
    try {
      await api.cancelOrder(order.id, reason, note.trim() || null);
      onDone();
    } catch (err) {
      // 409 = đơn vừa chuyển sang trạng thái không hủy được (thường là đã giao cho
      // đơn vị vận chuyển). Nói đúng việc đã xảy ra thay vì để khách đoán, và đóng
      // modal để danh sách được làm mới — đơn đã khác với thứ khách đang nhìn.
      if (err.status === 409) {
        setError('Đơn đã được giao cho đơn vị vận chuyển nên không thể hủy.');
        if (onStale) onStale();
      } else {
        setError(err.message);
      }
    } finally {
      setSubmitting(false);
    }
  }

  const inputClass = 'w-full px-3 py-2.5 rounded-control border border-line-strong bg-surface text-ink text-sm placeholder:text-ink-faint focus:ring-2 focus:ring-forest-500 focus:outline-none';

  return (
    <Sheet
      open={open}
      title="Hủy đơn hàng"
      onClose={onClose}
      footer={
        <div className="flex items-center gap-3">
          <BtnGhost onClick={onClose} className="flex-1" disabled={submitting}>
            Quay lại
          </BtnGhost>
          <BtnPrimary onClick={submit} disabled={!canSubmit} className="flex-1">
            {submitting ? 'Đang hủy...' : 'Xác nhận hủy'}
          </BtnPrimary>
        </div>
      }
    >
      <div className="space-y-4">
        {order && (
          <div className="rounded-control bg-bone-100 px-3 py-2.5 text-sm">
            <p className="text-ink-soft">
              Đơn <b className="text-ink font-mono">{order.orderCode}</b>
              {' · '}
              <b className="text-ink tabular">{fmtVND(order.totalAmount)} ₫</b>
            </p>
            {order.paymentMethod === 'TRANSFER' && order.paymentStatus !== 'PAID' && (
              <p className="text-xs text-ink-faint mt-1">
                Đơn chuyển khoản chưa được xác nhận thanh toán nên bạn không mất tiền.
              </p>
            )}
            {order.paymentMethod === 'TRANSFER' && order.paymentStatus === 'AWAITING_VERIFICATION' && (
              <p className="text-xs text-warning mt-1">
                Bạn đã báo chuyển khoản cho đơn này. Sau khi hủy, cửa hàng sẽ kiểm tra và
                hoàn tiền nếu đã nhận được.
              </p>
            )}
          </div>
        )}

        <div>
          <p className="block text-sm font-semibold text-ink mb-2">Lý do hủy</p>
          <div className="space-y-2">
            {REASONS.map(r => (
              <label
                key={r}
                className={`flex items-start gap-2.5 px-3 py-2.5 rounded-control border cursor-pointer transition-colors ${reason === r ? 'border-forest-600 bg-forest-50' : 'border-line-strong hover:border-forest-300'}`}
              >
                <input
                  type="radio"
                  name="cancel-reason"
                  value={r}
                  checked={reason === r}
                  onChange={() => setReason(r)}
                  className="mt-0.5 accent-forest-700"
                />
                <span className="text-sm text-ink">{r}</span>
              </label>
            ))}
          </div>
        </div>

        {needsNote && (
          <div>
            <label className="block text-sm font-semibold text-ink mb-1.5" htmlFor="cancel-note">
              Ghi rõ lý do <span className="text-danger">*</span>
            </label>
            <textarea
              id="cancel-note"
              value={note}
              onChange={e => setNote(e.target.value.slice(0, NOTE_MAX))}
              rows={3}
              maxLength={NOTE_MAX}
              placeholder="Vui lòng cho cửa hàng biết lý do"
              className={inputClass}
              aria-describedby="cancel-note-count"
            />
            <p id="cancel-note-count" className="text-xs text-ink-faint mt-1 text-right tabular">
              {note.length}/{NOTE_MAX}
            </p>
          </div>
        )}

        {error && (
          <div className="flex items-start gap-2 rounded-control border border-rose-200 bg-rose-50 text-danger p-3 text-sm">
            <Icon name="WarningCircle" size={18} className="mt-0.5 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        <p className="text-xs text-ink-faint">
          Hủy xong không khôi phục lại được. Nếu muốn mua lại, bạn cần đặt đơn mới.
        </p>
      </div>
    </Sheet>
  );
}
