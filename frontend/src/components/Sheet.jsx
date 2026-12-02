import React, { useEffect, useRef } from 'react';
import { Icon } from '../store/Ui.jsx';

/**
 * Khung modal dùng chung cho các bước trong luồng mua hàng.
 *
 * Vì sao có file này: dự án đã có InfoModal (nội dung footer) và components/Modal
 * (hộp thoại đơn giản, không bẫy focus, không thành bottom sheet). Hai chức năng
 * mới cần hộp thoại có: bẫy focus, đóng bằng Esc, khóa cuộn nền, và trên mobile
 * trượt lên như bottom sheet. Viết một khung dùng chung thay vì lặp lại ở hai nơi.
 *
 * Không thay thế hai modal cũ: chúng vẫn dùng cho mục đích của chúng.
 *
 * @param {boolean} open
 * @param {string}  title
 * @param {Function} onClose - gọi khi bấm X, bấm nền, hoặc nhấn Esc
 * @param {React.ReactNode} children
 * @param {React.ReactNode} footer - vùng nút hành động, luôn hiện ở đáy
 * @param {string}  labelledBy - id của tiêu đề, mặc định tự sinh
 */
export default function Sheet({
  open,
  title,
  onClose,
  children,
  footer = null,
  labelledBy,
  dismissible = true
}) {
  const panelRef = useRef(null);
  const returnFocusRef = useRef(null);
  const titleId = useRef(labelledBy || `sheet-title-${Math.random().toString(36).slice(2, 9)}`);

  // Ghi nhớ phần tử đang có focus để trả lại khi đóng.
  useEffect(() => {
    if (open) {
      returnFocusRef.current = document.activeElement;
    }
  }, [open]);

  // Khóa cuộn nền, bẫy focus, đóng bằng Esc.
  useEffect(() => {
    if (!open) return;

    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const panel = panelRef.current;
    const focusables = () => panel
      ? Array.from(panel.querySelectorAll(
        'button:not([disabled]), a[href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'
      )).filter(el => el.offsetParent !== null || el === document.activeElement)
      : [];

    function onKey(e) {
      if (e.key === 'Escape' && dismissible) {
        e.preventDefault();
        onClose?.();
        return;
      }
      if (e.key !== 'Tab' || !panel) return;
      const els = focusables();
      if (els.length === 0) return;
      const first = els[0];
      const last = els[els.length - 1];
      if (e.shiftKey && document.activeElement === first) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && document.activeElement === last) {
        e.preventDefault();
        first.focus();
      }
    }

    document.addEventListener('keydown', onKey);
    requestAnimationFrame(() => panel?.focus?.());

    return () => {
      document.body.style.overflow = prevOverflow;
      document.removeEventListener('keydown', onKey);
    };
  }, [open, onClose, dismissible]);

  // Trả focus về nơi mở modal khi đóng.
  useEffect(() => {
    if (open) return;
    const el = returnFocusRef.current;
    if (el && typeof el.focus === 'function') {
      requestAnimationFrame(() => el.focus());
    }
  }, [open]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-[80]"
      role="dialog"
      aria-modal="true"
      aria-labelledby={titleId.current}
    >
      <div
        className="absolute inset-0 bg-forest-950/60 backdrop-blur-sm modal-fade"
        onClick={dismissible ? onClose : undefined}
        aria-hidden="true"
      />

      <div
        ref={panelRef}
        tabIndex={-1}
        className="absolute inset-x-0 bottom-0 sm:inset-x-auto sm:top-1/2 sm:left-1/2 sm:-translate-x-1/2 sm:-translate-y-1/2 sm:bottom-auto sm:max-w-[560px] sm:w-[92vw] max-h-[88dvh] bg-surface-raised rounded-t-card sm:rounded-card shadow-pop flex flex-col modal-slide focus:outline-none"
      >
        <div className="flex items-center justify-between gap-3 px-5 py-4 border-b border-line shrink-0">
          <h2 id={titleId.current} className="display text-lg text-ink">{title}</h2>
          {dismissible && (
            <button
              type="button"
              onClick={onClose}
              className="w-9 h-9 rounded-control hover:bg-bone-100 grid place-items-center text-ink-soft transition-colors"
              aria-label="Đóng"
            >
              <Icon name="X" size={18} />
            </button>
          )}
        </div>

        <div className="overflow-y-auto px-5 py-5 flex-1">{children}</div>

        {footer && (
          <div className="px-5 py-4 border-t border-line shrink-0 bg-surface-raised">{footer}</div>
        )}
      </div>
    </div>
  );
}
