import React, { useEffect, useMemo, useState } from 'react';
import { Icon } from './Ui.jsx';
import { fmtDateTime } from '../utils/format.js';

/**
 * Khối "Quá trình giao hàng": kho xuất phát, điểm giao, khoảng cách, thời gian
 * dự kiến, đếm ngược và các mốc thời gian của đơn.
 *
 * <p>Dữ liệu lấy từ `tracking.shipment` do server tính sẵn. Giao diện không tự
 * suy ra khoảng cách hay ETA: con số hiển thị ở đây phải giống hệt con số server
 * đã dùng để hẹn giờ tự hoàn tất đơn. Nếu giao diện tự tính lại thì khách sẽ thấy
 * "còn 3 phút" trong khi hệ thống đã chuyển đơn sang "Đã giao" từ lâu.
 *
 * <p>Khối này chỉ đọc. Không có nút nào đổi trạng thái ở đây — trạng thái đơn do
 * server quyết định, khách và nhân viên đều không bấm được.
 */

const pad = (n) => String(n).padStart(2, '0');

/** Quãng đường dạng đọc được. Dưới 1 km thì hiện mét cho dễ hình dung. */
export function fmtKmValue(km) {
  if (km == null) return null;
  return km < 1 ? `${Math.round(km * 1000)} m` : `${km.toFixed(1)} km`;
}

/** Khoảng thời gian còn lại dạng đọc được. */
export function remainingLabel(seconds) {
  if (seconds == null) return null;
  const s = Math.max(0, Math.round(seconds));
  if (s < 60) return `${s} giây`;
  const m = Math.floor(s / 60);
  if (m < 60) return `${m} phút`;
  const h = Math.floor(m / 60);
  return `${h} giờ ${pad(m % 60)} phút`;
}

/**
 * Đồng hồ của một đơn đang giao.
 *
 * <p>Tính tại máy khách từ hai mốc server đã lưu (`shippingStartedAt` và
 * `estimatedAt`) nên số giây còn lại và thanh tiến độ vẫn chạy giữa hai lần
 * polling. Không tự đặt mốc mới: thiếu một trong hai mốc thì trả về đúng những gì
 * server gửi, không đoán bừa.
 *
 * @returns {{progress: number|null, remainingSeconds: number|null}}
 */
export function useShipmentClock(shipment, status) {
  const start = shipment?.shippingStartedAt ? Date.parse(shipment.shippingStartedAt) : null;
  const end = shipment?.estimatedAt ? Date.parse(shipment.estimatedAt) : null;
  const usable = start != null && end != null && end > start && !Number.isNaN(start) && !Number.isNaN(end);
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    if (!usable || status !== 'SHIPPING') return undefined;
    const id = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, [usable, status]);

  return useMemo(() => {
    if (status === 'DELIVERED') {
      return { progress: 1, remainingSeconds: 0 };
    }
    if (!usable) {
      // Không đủ mốc để tự chạy: dùng đúng con số server vừa trả.
      return {
        progress: shipment?.progress ?? null,
        remainingSeconds: shipment?.remainingSeconds ?? null
      };
    }
    const span = end - start;
    const progress = Math.min(1, Math.max(0, (now - start) / span));
    return { progress, remainingSeconds: Math.max(0, (end - now) / 1000) };
  }, [usable, status, now, start, end, shipment]);
}

/** Một dòng "nhãn — giá trị" trong bảng mốc thời gian. */
function Stamp({ label, value }) {
  return (
    <div>
      <div className="text-[11px] text-ink-faint">{label}</div>
      <div className={'text-xs ' + (value ? 'text-ink font-semibold' : 'text-ink-faint')}>
        {value || '—'}
      </div>
    </div>
  );
}

export default function ShipmentInfo({ shipment, status, orderedAt }) {
  const { progress, remainingSeconds } = useShipmentClock(shipment, status);

  if (!shipment) return null;

  const delivered = status === 'DELIVERED';
  const shipping = status === 'SHIPPING';
  const distance = fmtKmValue(shipment.distanceKm);
  const pct = progress == null ? null : Math.round(progress * 100);

  return (
    <div className="space-y-3">
      {/* Đơn đã giao xong: nói rõ kết quả, không để khách tự đoán từ nhãn trạng thái */}
      {delivered && (
        <div className="rounded-control border border-success/30 bg-success-bg px-3 py-2.5 inline-flex items-start gap-2 w-full">
          <Icon name="CheckCircle" size={18} className="text-success mt-0.5 shrink-0" weight="bold" />
          <div>
            <p className="text-sm font-bold text-success">Đơn hàng đã được giao thành công</p>
            {shipment.deliveredAt && (
              <p className="text-xs text-forest-800 mt-0.5">
                Lúc {fmtDateTime(shipment.deliveredAt)}
              </p>
            )}
          </div>
        </div>
      )}

      {/* Đang giao: đếm ngược là câu hỏi thật của khách */}
      {shipping && (
        <div className="rounded-control border border-forest-200 bg-forest-50 px-3 py-2.5">
          <div className="flex items-center justify-between gap-2">
            <span className="inline-flex items-center gap-1.5 text-sm font-bold text-forest-800">
              <Icon name="Truck" size={18} />
              Đang giao đến bạn
            </span>
            <span className="text-sm font-bold text-forest-900 tabular">
              {remainingSeconds == null
                ? (shipment.etaLabel || 'Đang cập nhật')
                : remainingSeconds <= 0
                  ? 'Sắp tới nơi'
                  : `Còn ${remainingLabel(remainingSeconds)}`}
            </span>
          </div>

          {/* Thanh tiến độ: vị trí xe tính từ mốc bắt đầu giao tới mốc dự kiến */}
          {pct != null && (
            <div className="mt-2.5">
              <div className="relative h-1.5 rounded-full bg-forest-200/70">
                <div
                  className="absolute inset-y-0 left-0 rounded-full bg-forest-600 transition-[width] duration-1000 ease-linear"
                  style={{ width: `${pct}%` }}
                />
                <span
                  className="absolute -top-1.5 -translate-x-1/2 transition-[left] duration-1000 ease-linear"
                  style={{ left: `${pct}%` }}
                  aria-hidden="true"
                >
                  <span className="flex h-4.5 w-4.5 items-center justify-center rounded-full bg-forest-800 text-bone-50 shadow-sm">
                    <Icon name="Truck" size={11} weight="fill" />
                  </span>
                </span>
              </div>
              <div className="mt-1 flex items-center justify-between text-[11px] text-ink-faint">
                <span>Kho</span>
                <span className="tabular">{pct}%</span>
                <span>Điểm giao</span>
              </div>
            </div>
          )}

          {shipment.estimatedAt && (
            <p className="mt-1.5 text-xs text-ink-soft">
              Dự kiến giao khoảng <b className="text-ink tabular">{fmtDateTime(shipment.estimatedAt)}</b>
            </p>
          )}
        </div>
      )}

      {/* Hai đầu tuyến: kho hàng cố định và địa chỉ khách đã nhập */}
      <div className="rounded-control border border-line bg-bone-100/60 p-3 space-y-2">
        <div className="flex items-start gap-2">
          <Icon name="Storefront" size={15} className="mt-0.5 shrink-0 text-forest-800" />
          <div className="min-w-0">
            <p className="text-[11px] text-ink-faint">Kho xuất phát</p>
            <p className="text-xs text-ink break-words">
              {shipment.warehouseAddress || 'Đang cập nhật'}
            </p>
          </div>
        </div>
        <div className="flex items-start gap-2">
          <Icon name="MapPin" size={15} className="mt-0.5 shrink-0 text-warning" />
          <div className="min-w-0">
            <p className="text-[11px] text-ink-faint">Điểm giao</p>
            <p className="text-xs text-ink break-words">
              {shipment.deliveryAddress || 'Đang cập nhật'}
            </p>
          </div>
        </div>

        {/* Khoảng cách và thời gian: chỉ hiện khi server thật sự có số */}
        <div className="flex flex-wrap items-center gap-x-4 gap-y-1 pt-1 border-t border-line text-xs">
          <span className="text-ink-soft">
            Khoảng cách:{' '}
            <b className="text-ink tabular">{distance || 'chưa xác định'}</b>
          </span>
          <span className="text-ink-soft">
            Thời gian dự kiến:{' '}
            <b className="text-ink tabular">
              {shipment.estimatedMinutes != null ? `${shipment.estimatedMinutes} phút` : 'chưa xác định'}
            </b>
          </span>
        </div>

        {/* Nói rõ con số là ước tính khi nó là ước tính */}
        {shipment.estimateSourceLabel && shipment.estimateSource && shipment.estimateSource !== 'ROUTE' && (
          <p className="text-[11px] text-warning inline-flex items-start gap-1">
            <Icon name="Info" size={12} className="mt-0.5 shrink-0" />
            {shipment.estimateSourceLabel}
          </p>
        )}
      </div>

      {/* Bốn mốc thời gian của đơn */}
      <div className="grid grid-cols-2 gap-x-3 gap-y-2">
        <Stamp label="Đặt hàng" value={orderedAt ? fmtDateTime(orderedAt) : null} />
        <Stamp label="Xác nhận" value={shipment.confirmedAt ? fmtDateTime(shipment.confirmedAt) : null} />
        <Stamp label="Bắt đầu giao" value={shipment.shippingStartedAt ? fmtDateTime(shipment.shippingStartedAt) : null} />
        <Stamp label="Đã giao" value={shipment.deliveredAt ? fmtDateTime(shipment.deliveredAt) : null} />
      </div>
    </div>
  );
}
