import React, { useEffect, useMemo, useState } from 'react';
import { api } from '../api/client.js';
import { fmtVND } from '../utils/format.js';
import { Icon } from './Ui.jsx';
import Sheet from '../components/Sheet.jsx';

/**
 * Khối chọn mã giảm giá cho trang thanh toán.
 *
 * Hai nhóm theo yêu cầu: "Dành riêng cho bạn" (mã theo hạng tài khoản) và
 * "Khuyến mãi chung". Mỗi mã hiện số tiền dự kiến giảm với giỏ hiện tại; mã
 * không dùng được vẫn hiện nhưng bị vô hiệu và kèm lý do cụ thể, để khách biết
 * cần thêm bao nhiêu tiền thay vì đoán.
 *
 * Quy tắc đã chọn: một đơn chỉ dùng một mã. Hiện hệ thống chưa có phí vận chuyển
 * riêng nên không có mã "miễn phí vận chuyển" để dùng kèm.
 *
 * @param {number} orderTotal - tạm tính của giỏ (trước giảm giá)
 * @param {string} paymentMethod - phương thức thanh toán đang chọn
 * @param {object|null} applied - mã đang áp dụng { code, discount } hoặc null
 * @param {Function} onApply - nhận { code, discount } khi áp dụng thành công
 * @param {Function} onRemove - bỏ mã đang áp dụng
 * @param {boolean} signedIn - khách đã đăng nhập chưa
 */
export default function VoucherPicker({
  orderTotal,
  paymentMethod,
  applied,
  onApply,
  onRemove,
  signedIn
}) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [open, setOpen] = useState(false);
  const [code, setCode] = useState('');
  const [checking, setChecking] = useState(false);
  const [message, setMessage] = useState(null); // { type: 'ok' | 'error', text }
  const [reloadKey, setReloadKey] = useState(0);

  // Nạp gợi ý mỗi khi giỏ hoặc phương thức thanh toán đổi: số tiền giảm phụ
  // thuộc cả hai, nên gợi ý cũ sẽ sai nếu giữ nguyên.
  useEffect(() => {
    let alive = true;
    setLoading(true);
    api.suggestVouchers(orderTotal, paymentMethod)
      .then(res => { if (alive) setData(res); })
      .catch(() => { if (alive) setData(null); })
      .finally(() => { if (alive) setLoading(false); });
    return () => { alive = false; };
  }, [orderTotal, paymentMethod, reloadKey]);

  const forYou = data?.forYou || [];
  const promotions = data?.promotions || [];
  const usableCount = useMemo(
    () => [...forYou, ...promotions].filter(v => v.eligible).length,
    [forYou, promotions]
  );

  async function handleApply() {
    setMessage(null);
    const trimmed = code.trim();
    if (!trimmed) return;
    setChecking(true);
    try {
      const res = await api.validateVoucher(trimmed, orderTotal, paymentMethod);
      if (res.eligible) {
        onApply({ code: res.code, discount: res.estimatedDiscount });
        setMessage({ type: 'ok', text: `Đã áp dụng ${res.code}: giảm ${fmtVND(res.estimatedDiscount)} ₫` });
        setOpen(false);
        setCode('');
      } else {
        setMessage({ type: 'error', text: res.reason || 'Mã giảm giá không dùng được cho đơn này.' });
      }
    } catch (err) {
      setMessage({ type: 'error', text: err.message });
    } finally {
      setChecking(false);
    }
  }

  function pick(voucher) {
    if (!voucher.eligible) return;
    onApply({ code: voucher.code, discount: voucher.estimatedDiscount });
    setMessage({ type: 'ok', text: `Đã áp dụng ${voucher.code}: giảm ${fmtVND(voucher.estimatedDiscount)} ₫` });
    setOpen(false);
  }

  function remove() {
    onRemove();
    setMessage(null);
    setReloadKey(k => k + 1); // trả lượt hiển thị: gợi ý có thể đổi
  }

  const inputClass = 'w-full px-3 py-2.5 rounded-control border border-line-strong bg-surface text-ink text-sm placeholder:text-ink-faint focus:ring-2 focus:ring-forest-500 focus:outline-none';

  return (
    <div>
      <label className="block text-sm font-semibold text-ink mb-1.5">Mã giảm giá</label>

      {applied ? (
        <div className="flex items-center justify-between gap-2 rounded-control border border-success/30 bg-success-bg px-3 py-2.5">
          <div className="min-w-0">
            <div className="text-sm font-bold text-ink truncate">
              <Icon name="Tag" size={14} className="inline mr-1" />
              {applied.code}
            </div>
            <div className="text-xs text-success">Giảm {fmtVND(applied.discount)} ₫</div>
          </div>
          <button
            type="button"
            onClick={remove}
            className="shrink-0 text-xs font-semibold text-ink-soft hover:text-danger px-2 py-1 rounded-control"
          >
            Bỏ mã
          </button>
        </div>
      ) : (
        <div className="flex gap-2">
          <input
            value={code}
            onChange={e => setCode(e.target.value)}
            onKeyDown={e => { if (e.key === 'Enter') { e.preventDefault(); handleApply(); } }}
            placeholder="Nhập mã khuyến mãi"
            aria-label="Mã giảm giá"
            className={inputClass + ' uppercase'}
          />
          <button
            type="button"
            onClick={handleApply}
            disabled={checking || !code.trim()}
            className="px-4 py-2.5 rounded-control bg-forest-800 hover:bg-forest-700 disabled:opacity-50 text-bone-50 text-sm font-semibold transition-colors shrink-0"
          >
            {checking ? '...' : 'Áp dụng'}
          </button>
        </div>
      )}

      {message && (
        <div
          role="status"
          className={`mt-2 text-xs rounded-control border px-3 py-2 ${
            message.type === 'ok'
              ? 'text-success bg-success-bg border-success/20'
              : 'text-danger bg-rose-50 border-rose-200'
          }`}
        >
          {message.text}
        </div>
      )}

      {/* Nút mở danh sách gợi ý */}
      <button
        type="button"
        onClick={() => setOpen(true)}
        className="mt-2 w-full flex items-center justify-between gap-2 rounded-control border border-line-strong hover:border-forest-400 px-3 py-2.5 text-sm transition-colors"
      >
        <span className="inline-flex items-center gap-1.5 text-ink font-semibold">
          <Icon name="Tag" size={16} />
          Xem mã giảm giá
        </span>
        <span className="text-xs text-ink-faint">
          {loading ? 'Đang tải...' : usableCount > 0 ? `${usableCount} mã dùng được` : 'Chưa có mã'}
        </span>
      </button>

      <Sheet
        open={open}
        title="Mã giảm giá"
        onClose={() => setOpen(false)}
        footer={
          <button
            type="button"
            onClick={() => setOpen(false)}
            className="w-full py-2.5 rounded-control border border-line-strong text-sm font-semibold text-ink hover:bg-bone-100 transition-colors"
          >
            Đóng
          </button>
        }
      >
        {loading && <p className="text-sm text-ink-faint">Đang tải mã giảm giá...</p>}

        {!loading && (
          <div className="space-y-5">
            {data?.tierLabel && (
              <div className="text-xs text-ink-soft">
                Hạng tài khoản của bạn: <b className="text-ink">{data.tierLabel}</b>
              </div>
            )}

            {!signedIn && (
              <div className="rounded-control border border-line bg-bone-100 px-3 py-2.5 text-xs text-ink-soft">
                Bạn đang xem với tư cách khách. Đăng nhập để xem thêm ưu đãi dành riêng cho tài khoản.
              </div>
            )}

            {forYou.length > 0 && (
              <Group title="Dành riêng cho bạn" items={forYou} onPick={pick} appliedCode={applied?.code} />
            )}

            <Group title="Khuyến mãi chung" items={promotions} onPick={pick} appliedCode={applied?.code} />

            {forYou.length === 0 && promotions.length === 0 && (
              <p className="text-sm text-ink-faint">Hiện chưa có mã giảm giá nào.</p>
            )}
          </div>
        )}
      </Sheet>
    </div>
  );
}

function Group({ title, items, onPick, appliedCode }) {
  if (items.length === 0) return null;
  return (
    <div>
      <h3 className="text-sm font-extrabold text-ink mb-2">{title}</h3>
      <div className="space-y-2">
        {items.map(v => (
          <VoucherCard key={v.code} voucher={v} onPick={onPick} appliedCode={appliedCode} />
        ))}
      </div>
    </div>
  );
}

function VoucherCard({ voucher, onPick, appliedCode }) {
  const isApplied = appliedCode === voucher.code;
  const disabled = !voucher.eligible;

  return (
    <div
      className={`rounded-control border p-3 ${
        disabled ? 'border-line bg-bone-100 opacity-70' : 'border-success/30 bg-success-bg'
      }`}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="min-w-0">
          <div className="flex items-center gap-1.5 flex-wrap">
            <span className="text-sm font-extrabold text-ink truncate">{voucher.name || voucher.code}</span>
            {voucher.best && (
              <span className="text-[10px] font-bold uppercase tracking-wide text-bone-50 bg-forest-800 rounded px-1.5 py-0.5">
                Tiết kiệm nhiều nhất
              </span>
            )}
          </div>
          {voucher.description && (
            <p className="text-xs text-ink-soft mt-1">{voucher.description}</p>
          )}
          <p className="text-xs text-ink-faint mt-1">
            Mã: <span className="font-mono">{voucher.code}</span>
            {voucher.minOrder > 0 && <> · Đơn từ {fmtVND(voucher.minOrder)} ₫</>}
            {voucher.endDate && <> · HSD {voucher.endDate}</>}
          </p>
          {voucher.eligible ? (
            <p className="text-xs font-semibold text-success mt-1">
              Giảm khoảng {fmtVND(voucher.estimatedDiscount)} ₫
            </p>
          ) : (
            <p className="text-xs font-semibold text-danger mt-1">{voucher.reason}</p>
          )}
        </div>

        <button
          type="button"
          disabled={disabled || isApplied}
          onClick={() => onPick(voucher)}
          className={`shrink-0 px-3 py-1.5 rounded-control text-xs font-bold transition-colors ${
            isApplied
              ? 'bg-forest-100 text-forest-800'
              : disabled
                ? 'bg-bone-200 text-ink-faint cursor-not-allowed'
                : 'bg-forest-800 hover:bg-forest-700 text-bone-50'
          }`}
        >
          {isApplied ? 'Đang dùng' : disabled ? 'Không dùng được' : 'Dùng'}
        </button>
      </div>
    </div>
  );
}
