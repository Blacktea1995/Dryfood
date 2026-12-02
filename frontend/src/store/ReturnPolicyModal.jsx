import React from 'react';
import Sheet from '../components/Sheet.jsx';
import { Icon } from './Ui.jsx';
import { RETURN_POLICY } from './siteConfig.js';

/**
 * Modal chính sách đổi trả hiện ra khi khách bấm "Đặt hàng".
 *
 * Chặn giữa lúc bấm và lúc gửi đơn: chỉ khi khách tick đồng ý thì mới gọi API
 * tạo đơn. Nhờ vậy server luôn nhận được cờ đồng ý thật, không phải suy đoán.
 *
 * Số liệu chính sách lấy từ API `/api/policies/return`, tức là từ cấu hình phía
 * server. Nếu server chưa cấu hình (policy.configured === false) thì hiện
 * "Đang cập nhật" — không tự bịa số ngày.
 *
 * @param {boolean}  open
 * @param {object}   policy    - { version, days, condition, process, configured }
 * @param {boolean}  loading   - đang tải chính sách
 * @param {boolean}  accepted  - khách đã tick
 * @param {Function} onToggle
 * @param {Function} onClose
 * @param {Function} onConfirm
 * @param {boolean}  submitting
 * @param {Function} onOpenFullPolicy - mở nội dung đầy đủ (tái dùng InfoModal footer)
 */
export default function ReturnPolicyModal({
  open,
  policy,
  loading = false,
  accepted,
  onToggle,
  onClose,
  onConfirm,
  submitting = false,
  onOpenFullPolicy
}) {
  const configured = policy?.configured;
  // Dùng giá trị từ server; chỉ rơi về placeholder của siteConfig khi server
  // chưa trả về gì (đang tải hoặc lỗi mạng).
  const days = configured ? policy.days : RETURN_POLICY.days;
  const condition = configured ? policy.condition : RETURN_POLICY.condition;

  return (
    <Sheet
      open={open}
      title="Chính sách đổi trả"
      onClose={onClose}
      footer={
        <div className="space-y-2.5">
          <button
            type="button"
            onClick={onConfirm}
            disabled={!accepted || submitting || loading}
            className="w-full inline-flex items-center justify-center gap-2 rounded-control bg-forest-800 hover:bg-forest-700 disabled:bg-bone-300 disabled:text-ink-faint disabled:cursor-not-allowed text-bone-50 px-5 py-3 text-sm font-bold transition-colors"
          >
            {submitting ? 'Đang đặt hàng...' : 'Xác nhận đặt hàng'}
          </button>
          <button
            type="button"
            onClick={onClose}
            className="w-full rounded-control border border-line-strong bg-surface hover:bg-bone-100 text-ink px-5 py-2.5 text-sm font-semibold transition-colors"
          >
            Quay lại
          </button>
        </div>
      }
    >
      <div className="space-y-5">
        <p className="text-sm text-ink-soft leading-relaxed">
          Trước khi đặt hàng, bạn vui lòng đọc chính sách đổi trả dưới đây.
        </p>

        {loading ? (
          <p className="text-sm text-ink-faint">Đang tải chính sách…</p>
        ) : (
          <div className="space-y-4">
            <div className="rounded-control border border-line bg-bone-50 p-4">
              <div className="text-xs font-bold uppercase tracking-wide text-ink-faint">Thời hạn</div>
              <div className="text-sm font-semibold text-ink mt-1">
                {configured ? `${days} ngày kể từ khi nhận hàng` : days}
              </div>
            </div>

            <div className="rounded-control border border-line bg-bone-50 p-4">
              <div className="text-xs font-bold uppercase tracking-wide text-ink-faint">Điều kiện</div>
              <div className="text-sm text-ink-soft mt-1 leading-relaxed">{condition}</div>
            </div>

            {configured && policy.process && (
              <div className="rounded-control border border-line bg-bone-50 p-4">
                <div className="text-xs font-bold uppercase tracking-wide text-ink-faint">Quy trình</div>
                <div className="text-sm text-ink-soft mt-1 leading-relaxed">{policy.process}</div>
              </div>
            )}

            {!configured && (
              <div className="flex items-start gap-2 rounded-control border border-warning/30 bg-warning-bg text-ink p-3 text-xs leading-relaxed">
                <Icon name="WarningCircle" size={16} className="shrink-0 mt-0.5" />
                <span>Một số nội dung chính sách đang được cửa hàng cập nhật.</span>
              </div>
            )}

            {typeof onOpenFullPolicy === 'function' && (
              <button
                type="button"
                onClick={onOpenFullPolicy}
                className="inline-flex items-center gap-1.5 text-sm font-semibold text-forest-700 hover:text-forest-800 underline underline-offset-2"
              >
                Xem chính sách đầy đủ
                <Icon name="ArrowRight" size={14} weight="bold" />
              </button>
            )}

            {policy?.version && configured && (
              <p className="text-xs text-ink-faint">Phiên bản chính sách: {policy.version}</p>
            )}
          </div>
        )}

        <label className="flex items-start gap-3 rounded-control border-2 border-line-strong p-3 cursor-pointer hover:border-forest-300 transition-colors">
          <input
            type="checkbox"
            checked={accepted}
            onChange={e => onToggle(e.target.checked)}
            className="mt-0.5 w-4 h-4 accent-forest-700 shrink-0"
          />
          <span className="text-sm text-ink leading-relaxed">
            Tôi đã đọc và đồng ý với chính sách đổi trả
          </span>
        </label>
      </div>
    </Sheet>
  );
}
