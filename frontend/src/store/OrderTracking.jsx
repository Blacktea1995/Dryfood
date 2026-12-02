import React, { useEffect, useRef, useState } from 'react';
import { Icon } from './Ui.jsx';
import TrackingMap from './TrackingMap.jsx';

/**
 * Khối "Theo dõi đơn hàng" trong chi tiết đơn: dòng thời gian + bản đồ.
 *
 * Dòng thời gian lấy từ server (`tracking.timeline`) chứ không tự suy ra từ
 * `status` ở trình duyệt. Lý do: chỉ server mới biết mốc thời gian thật của từng
 * bước, ai làm (khách / nhân viên / shipper / hệ thống), và bước nào là bước hiện
 * tại. Nếu để trình duyệt tự đoán thì hai nơi có thể nói hai chuyện khác nhau về
 * cùng một đơn.
 */

const ACTOR_LABEL = {
  CUSTOMER: 'Khách hàng',
  STAFF: 'Nhân viên',
  SHIPPER: 'Người giao hàng',
  SYSTEM: 'Hệ thống'
};

function fmtAt(iso) {
  if (!iso) return null;
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return null;
  const pad = (n) => String(n).padStart(2, '0');
  return `${pad(d.getHours())}:${pad(d.getMinutes())} · ${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()}`;
}

/**
 * Polling 10 giây khi đơn đang giao.
 *
 * Ba điều kiện, đủ cả ba mới chạy: đơn đang ở trạng thái SHIPPING, tab đang được
 * nhìn thấy, và không có yêu cầu nào đang bay. Thiếu điều kiện thứ ba thì mạng
 * chậm sẽ tạo ra một hàng đợi request chồng lên nhau.
 *
 * Không dùng WebSocket: một đơn hàng đổi trạng thái vài lần trong vài chục phút,
 * mở kết nối thường trực cho mỗi khách đang xem là không tương xứng.
 */
const POLL_MS = 10_000;

export default function OrderTracking({ tracking, loading, error, onPickDeliveryPoint, onRefresh }) {
  const [lastUpdated, setLastUpdated] = useState(null);
  const inFlight = useRef(false);

  useEffect(() => {
    if (!tracking || tracking.status !== 'SHIPPING' || typeof onRefresh !== 'function') {
      return undefined;
    }
    let alive = true;

    async function tick() {
      if (document.visibilityState !== 'visible' || inFlight.current) return;
      inFlight.current = true;
      try {
        await onRefresh();
        if (alive) setLastUpdated(new Date());
      } catch {
        /* lỗi mạng tạm thời: giữ dữ liệu đang hiện, lần sau thử lại */
      } finally {
        inFlight.current = false;
      }
    }

    const id = setInterval(tick, POLL_MS);
    return () => {
      alive = false;
      clearInterval(id);
    };
  }, [tracking?.status, onRefresh]);
  if (loading) {
    return (
      <div className="hairline pt-3">
        <p className="text-sm font-semibold text-ink mb-2">Theo dõi đơn hàng</p>
        <div className="h-[120px] rounded-control bg-bone-100 animate-pulse" />
      </div>
    );
  }

  if (error) {
    return (
      <div className="hairline pt-3">
        <p className="text-sm font-semibold text-ink mb-2">Theo dõi đơn hàng</p>
        <p className="text-xs text-ink-faint">{error}</p>
      </div>
    );
  }

  if (!tracking) return null;

  const steps = tracking.timeline || [];
  // Server trả null cho điểm nào chưa có thật; chỉ cần một điểm là vẽ được bản đồ.
  const hasMap = Boolean(tracking.shop || tracking.delivery || tracking.shipper);

  return (
    <div className="hairline pt-3 space-y-4">
      <div className="flex items-center justify-between">
        <p className="text-sm font-semibold text-ink">Theo dõi đơn hàng</p>
        <span className="text-xs text-ink-faint">{tracking.statusLabel}</span>
      </div>

      {/* Dòng thời gian */}
      {steps.length > 0 && (
        <ol className="space-y-0">
          {steps.map((s, i) => {
            const reached = s.done || s.current;
            return (
              <li key={`${s.status}-${i}`} className="flex gap-3">
                {/* Cột mốc: đường nối chỉ vẽ khi còn bước phía sau */}
                <div className="flex flex-col items-center shrink-0">
                  <span
                    className={
                      'w-2.5 h-2.5 rounded-full mt-1.5 ring-2 ' +
                      (s.current
                        ? 'bg-forest-600 ring-forest-200'
                        : reached
                          ? 'bg-forest-500 ring-forest-100'
                          : 'bg-line-strong ring-transparent')
                    }
                  />
                  {i < steps.length - 1 && (
                    <span className={'w-0.5 flex-1 min-h-[18px] ' + (reached ? 'bg-forest-200' : 'bg-line')} />
                  )}
                </div>

                <div className={'pb-3 flex-1 ' + (reached ? '' : 'opacity-60')}>
                  <div className="flex items-baseline justify-between gap-2">
                    <span className={'text-sm ' + (s.current ? 'font-bold text-ink' : 'font-semibold text-ink')}>
                      {s.label}
                    </span>
                    {s.at && <span className="text-[11px] text-ink-faint shrink-0 tabular">{fmtAt(s.at)}</span>}
                  </div>
                  {s.description && <p className="text-xs text-ink-faint mt-0.5">{s.description}</p>}
                  {s.actorType && s.actorName && (
                    <p className="text-[11px] text-ink-faint mt-0.5 inline-flex items-center gap-1">
                      <Icon name="UserCircle" size={12} />
                      {ACTOR_LABEL[s.actorType] || s.actorType}: {s.actorName}
                    </p>
                  )}
                  {s.current && !s.at && (
                    <p className="text-[11px] text-warning mt-0.5">Đang chờ xử lý</p>
                  )}
                </div>
              </li>
            );
          })}
        </ol>
      )}

      {/* Bản đồ: chỉ khi server nói có ít nhất một điểm thật để vẽ */}
      {hasMap ? (
        <TrackingMap
          tracking={tracking}
          onPickDeliveryPoint={onPickDeliveryPoint}
          lastUpdated={lastUpdated}
        />
      ) : (
        <div className="rounded-control border border-line bg-bone-100 px-3 py-2.5 text-xs text-ink-faint inline-flex items-start gap-2">
          <Icon name="MapPin" size={14} className="mt-0.5 shrink-0" />
          <span>Chưa có vị trí nào để hiển thị trên bản đồ.</span>
        </div>
      )}
    </div>
  );
}
