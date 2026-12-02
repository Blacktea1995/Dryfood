import React, { useEffect, useMemo, useRef, useState } from 'react';
import { MapContainer, TileLayer, Marker, Popup, Polyline, useMap } from 'react-leaflet';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { Icon, BtnGhost, BtnPrimary } from './Ui.jsx';
import { useShipmentClock, remainingLabel } from './ShipmentInfo.jsx';

/**
 * Bản đồ theo dõi đơn hàng.
 *
 * Hai quyết định đáng nói:
 *
 * 1. **Không bịa điểm.** Server trả `null` cho kho / điểm giao / shipper khi chưa có
 *    dữ liệu thật, kèm `notices` giải thích. Ở đây chỉ vẽ cái có thật. Vẽ một điểm
 *    giao bịa ra còn tệ hơn không vẽ gì, vì khách sẽ tin vào toạ độ sai.
 * 2. **Nói rõ tuyến là ước tính khi nó là ước tính.** Khi không gọi được dịch vụ dẫn
 *    đường, server trả tuyến thẳng và `source: 'STRAIGHT'`; bản đồ vẽ nét đứt và ghi
 *    chú, để khách không tưởng đó là con đường thật.
 *
 * Leaflet cần thẻ DOM thật và tự đo kích thước, nên khi bản đồ nằm trong modal vừa
 * mở thì phải gọi `invalidateSize()` — nếu không nó đo được khung 0px và hiện ra ô
 * xám trống.
 */

/** Icon Leaflet dựng bằng HTML để không phụ thuộc file ảnh (Vite không tự copy). */
function pinIcon(color, glyph) {
  return L.divIcon({
    className: 'df-map-pin',
    html: `
      <div style="
        width:32px;height:32px;border-radius:50% 50% 50% 0;
        transform:rotate(-45deg);
        background:${color};
        border:2px solid #fff;
        box-shadow:0 3px 10px rgba(24,35,31,.35);
        display:flex;align-items:center;justify-content:center;">
        <span style="transform:rotate(45deg);color:#fff;font-size:13px;font-weight:700;line-height:1;">${glyph}</span>
      </div>`,
    iconSize: [32, 32],
    iconAnchor: [16, 32],
    popupAnchor: [0, -30]
  });
}

const ICONS = {
  SHOP: pinIcon('#245647', 'K'),
  DELIVERY: pinIcon('#c98a2b', 'G'),
  SHIPPER: pinIcon('#b3261e', 'S')
};

/**
 * Icon xe tải cho chuyến đang chạy.
 *
 * Khác pin tròn: đây là phương tiện đang di chuyển, không phải một địa điểm cố
 * định. Hình tròn có viền trắng giúp nó nổi trên nền bản đồ ở mọi mức zoom.
 */
const TRUCK_ICON = L.divIcon({
  className: 'df-map-truck',
  html: `
    <div style="
      width:34px;height:34px;border-radius:50%;
      background:#245647;border:2px solid #fff;
      box-shadow:0 3px 10px rgba(24,35,31,.4);
      display:flex;align-items:center;justify-content:center;">
      <svg width="18" height="18" viewBox="0 0 256 256" fill="#F7F4EC" aria-hidden="true">
        <path d="M255.4 117.3 236 80a16 16 0 0 0-14.3-8.8h-45.9V48a16 16 0 0 0-16-16H32a16 16 0 0 0-16 16v128a16 16 0 0 0 16 16h12.3a40 40 0 0 0 74.1 0h58.3a40 40 0 0 0 76.6-2.4l.3-1a39 39 0 0 0 .4-26.3l-1-3ZM80 192a24 24 0 1 1 24-24 24 24 0 0 1-24 24Zm95.9-104H192v64h-52v-64h35.9ZM200 192a24 24 0 1 1 24-24 24 24 0 0 1-24 24Z"/>
      </svg>
    </div>`,
  iconSize: [34, 34],
  iconAnchor: [17, 17],
  popupAnchor: [0, -18]
});

/**
 * Điểm nằm trên tuyến tại một phần `t` của tổng chiều dài (0 = kho, 1 = điểm giao).
 *
 * <p>Tính theo chiều dài từng đoạn chứ không phải theo số điểm: tuyến OSRM có đoạn
 * dài đoạn ngắn, chia đều theo số điểm thì xe chạy giật và tới sai chỗ.
 *
 * @returns {[number, number] | null} null khi không đủ dữ liệu để nội suy
 */
function pointAlong(points, t) {
  if (!Array.isArray(points) || points.length < 2) return null;
  const frac = Math.min(1, Math.max(0, t));

  const segLen = [];
  let total = 0;
  for (let i = 1; i < points.length; i++) {
    const d = Math.hypot(points[i][0] - points[i - 1][0], points[i][1] - points[i - 1][1]);
    segLen.push(d);
    total += d;
  }
  if (total === 0) return points[0];

  let target = frac * total;
  for (let i = 0; i < segLen.length; i++) {
    if (target <= segLen[i] || i === segLen.length - 1) {
      const r = segLen[i] === 0 ? 0 : Math.min(1, target / segLen[i]);
      const [aLat, aLng] = points[i];
      const [bLat, bLng] = points[i + 1];
      return [aLat + (bLat - aLat) * r, aLng + (bLng - aLng) * r];
    }
    target -= segLen[i];
  }
  return points[points.length - 1];
}

/** Vừa khung bản đồ theo các điểm đang có, và đo lại kích thước sau khi modal mở. */
function FitBounds({ points }) {
  const map = useMap();

  useEffect(() => {
    // Modal vừa mount: khung có thể còn 0px nếu đo ngay. Đo lại sau một nhịp.
    const t = setTimeout(() => map.invalidateSize(), 60);
    return () => clearTimeout(t);
  }, [map]);

  useEffect(() => {
    if (!points.length) return;
    if (points.length === 1) {
      map.setView(points[0], 14);
      return;
    }
    // padding để pin không bị cắt ở mép khung.
    map.fitBounds(L.latLngBounds(points), { padding: [34, 34], maxZoom: 15 });
  }, [map, points]);

  return null;
}

function fmtKm(meters) {
  if (meters == null) return null;
  if (meters < 1000) return `${Math.round(meters)} m`;
  return `${(meters / 1000).toFixed(1)} km`;
}

function fmtMinutes(seconds) {
  if (seconds == null) return null;
  const m = Math.round(seconds / 60);
  if (m < 60) return `${m} phút`;
  const h = Math.floor(m / 60);
  return `${h} giờ ${m % 60} phút`;
}

export default function TrackingMap({ tracking, onPickDeliveryPoint, lastUpdated }) {
  const [picking, setPicking] = useState(false);
  const [picked, setPicked] = useState(null);
  const mapRef = useRef(null);

  const shop = tracking?.shop || null;
  const delivery = tracking?.delivery || null;
  const shipper = tracking?.shipper || null;
  const route = tracking?.route || null;

  const markers = useMemo(
    () => [shop, delivery, shipper].filter(Boolean),
    [shop, delivery, shipper]
  );

  const bounds = useMemo(() => markers.map((p) => [p.lat, p.lng]), [markers]);

  // Đồng hồ chạy theo hai mốc server đã lưu, nên xe vẫn nhích giữa hai lần hỏi lại.
  const shipment = tracking?.shipment || null;
  const { progress, remainingSeconds } = useShipmentClock(shipment, tracking?.status);

  /**
   * Vị trí xe trên tuyến.
   *
   * <p>Thứ tự ưu tiên có lý do: vị trí shipper thật (nếu có ai gửi) luôn đúng hơn
   * một điểm nội suy. Chỉ khi không có shipper thật mới suy ra từ tiến độ thời gian,
   * và chỉ khi có tuyến để chạy dọc. Thiếu bất kỳ điều kiện nào thì không vẽ xe.
   */
  const truck = useMemo(() => {
    if (tracking?.status !== 'SHIPPING') return null;
    if (shipper?.lat != null && shipper?.lng != null) return [shipper.lat, shipper.lng];
    if (progress == null) return null;
    return pointAlong(route?.points, progress);
  }, [tracking?.status, shipper, progress, route]);

  /** Nhận toạ độ khi khách bấm trên bản đồ để ghim điểm giao. */
  function MapClickHandler() {
    const map = useMap();
    useEffect(() => {
      mapRef.current = map;
      if (!picking) return undefined;
      function handle(e) {
        setPicked({ lat: e.latlng.lat, lng: e.latlng.lng });
      }
      map.on('click', handle);
      return () => map.off('click', handle);
    }, [map]);
    return null;
  }

  if (!tracking) return null;

  const canPick = typeof onPickDeliveryPoint === 'function'
    && tracking.status !== 'DELIVERED'
    && tracking.status !== 'CANCELLED';

  return (
    <div className="space-y-3">
      {/* Tóm tắt khoảng cách: câu hỏi thật của khách là "còn bao xa" */}
      {route && (
        <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm">
          <span className="inline-flex items-center gap-1.5 text-ink">
            <Icon name="Truck" size={16} />
            <b className="tabular">{fmtKm(route.distanceMeters)}</b>
            <span className="text-ink-faint">còn lại</span>
          </span>
          <span className="text-ink-faint">
            khoảng <b className="text-ink tabular">{fmtMinutes(route.durationSeconds)}</b> nữa
          </span>
          {route.source === 'STRAIGHT' && (
            <span className="text-[11px] text-warning bg-warning-bg border border-warning/25 rounded px-1.5 py-0.5">
              Ước tính theo đường thẳng
            </span>
          )}
        </div>
      )}

      <div className="relative rounded-card overflow-hidden border border-line h-[320px] md:h-[380px]">
        <MapContainer
          center={bounds[0] || [16.0, 106.0]}
          zoom={6}
          scrollWheelZoom={false}
          style={{ height: '100%', width: '100%' }}
          attributionControl
        >
          <TileLayer
            url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
            maxZoom={19}
          />

          <FitBounds points={bounds} />
          <MapClickHandler />

          {/* Tuyến đường. Nét đứt khi là đường dự phòng, để mắt thấy ngay nó khác. */}
          {route && route.points?.length > 1 && (
            <Polyline
              positions={route.points}
              pathOptions={
                route.source === 'STRAIGHT'
                  ? { color: '#8a5b12', weight: 3, opacity: 0.8, dashArray: '8 8' }
                  : { color: '#2f6b58', weight: 4, opacity: 0.9 }
              }
            />
          )}

          {markers.map((p) => (
            <Marker key={p.kind} position={[p.lat, p.lng]} icon={ICONS[p.kind] || ICONS.SHOP}>
              <Popup>
                <div className="text-sm">
                  <div className="font-semibold">{p.label}</div>
                  {p.note && <div className="text-xs text-neutral-600">{p.note}</div>}
                  {p.kind === 'SHIPPER' && tracking.shipperLocationAge && (
                    <div className="text-xs text-neutral-500">
                      Cập nhật {tracking.shipperLocationAge}
                    </div>
                  )}
                </div>
              </Popup>
            </Marker>
          ))}

          {/* Điểm khách vừa bấm để ghim, hiện trước khi lưu */}
          {picked && (
            <Marker position={[picked.lat, picked.lng]} icon={pinIcon('#3f826c', '+')}>
              <Popup>Điểm bạn vừa chọn</Popup>
            </Marker>
          )}

          {/* Xe đang chạy: chỉ hiện khi đơn thật sự đang giao và có tuyến để chạy dọc.
              Không có tuyến thì không bịa ra một vị trí xe — khách sẽ tưởng hàng đang
              ở chỗ đó. */}
          {truck && (
            <Marker position={truck} icon={TRUCK_ICON} zIndexOffset={600}>
              <Popup>
                <div className="text-sm">
                  <div className="font-semibold">Xe đang giao hàng</div>
                  <div className="text-xs text-neutral-600">
                    {remainingSeconds == null
                      ? 'Chưa xác định thời gian còn lại'
                      : remainingSeconds <= 0
                        ? 'Sắp tới nơi'
                        : `Còn khoảng ${remainingLabel(remainingSeconds)}`}
                  </div>
                  <div className="text-xs text-neutral-500">
                    Vị trí ước tính theo tiến độ chuyến đi
                  </div>
                </div>
              </Popup>
            </Marker>
          )}
        </MapContainer>

        {/* Nhãn mô phỏng: đặt đè lên bản đồ để không ai nhầm là GPS thật */}
        {tracking.simulation && (
          <div className="absolute top-2 left-2 z-[400] rounded bg-warning-bg border border-warning/40 px-2 py-1 text-[11px] font-semibold text-warning">
            Vị trí mô phỏng — không phải GPS thật
          </div>
        )}

        {/* Giờ cập nhật gần nhất: khách cần biết con số này mới hay cũ.
            Đặt trên-phải vì góc dưới-phải là chỗ Leaflet gắn dòng bản quyền
            OpenStreetMap — để chung một góc thì hai thứ đè lên nhau. */}
        {lastUpdated && (
          <div className="absolute top-2 right-2 z-[400] rounded bg-surface-raised/90 border border-line px-2 py-0.5 text-[11px] text-ink-faint tabular">
            Cập nhật lúc {lastUpdated.toLocaleTimeString('vi-VN')}
          </div>
        )}

        {picking && (
          <div className="absolute bottom-7 left-2 right-2 z-[400] rounded bg-forest-900/90 text-bone-50 px-3 py-2 text-xs">
            Bấm vào bản đồ để chọn vị trí giao hàng của bạn.
          </div>
        )}
      </div>

      {/* Vì sao thiếu điểm: nói thẳng thay vì để khách đoán */}
      {tracking.notices?.length > 0 && (
        <ul className="space-y-1">
          {tracking.notices.map((n) => (
            <li key={n} className="text-xs text-ink-faint inline-flex items-start gap-1.5">
              <Icon name="Info" size={13} className="mt-0.5 shrink-0" />
              <span>{n}</span>
            </li>
          ))}
        </ul>
      )}

      {canPick && (
        <div className="space-y-2">
          {!picking ? (
            <BtnGhost onClick={() => setPicking(true)} className="w-full">
              <Icon name="MapPin" size={16} />
              {delivery ? 'Chỉnh vị trí giao hàng trên bản đồ' : 'Chọn vị trí giao hàng trên bản đồ'}
            </BtnGhost>
          ) : (
            <div className="flex items-center gap-2">
              <BtnGhost
                onClick={() => { setPicking(false); setPicked(null); }}
                className="flex-1"
              >
                Hủy
              </BtnGhost>
              <BtnPrimary
                disabled={!picked}
                onClick={() => {
                  onPickDeliveryPoint(picked);
                  setPicking(false);
                  setPicked(null);
                }}
                className="flex-1"
              >
                Lưu vị trí
              </BtnPrimary>
            </div>
          )}
          <p className="text-[11px] text-ink-faint text-center">
            Vị trí bạn ghim chỉ dùng để hiển thị trên bản đồ theo dõi đơn này.
          </p>
        </div>
      )}
    </div>
  );
}
