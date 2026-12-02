import React, { useEffect, useState } from 'react';
import { api } from '../api/client.js';
import Modal from '../components/Modal.jsx';

const EMPTY = {
  code: '',
  type: 'AMOUNT',
  value: '',
  maxDiscount: '',
  minOrder: '',
  startDate: todayStr(),
  endDate: '',
  quantity: '',
  active: true,
  description: '',
  name: '',
  audience: 'ALL',
  usageLimitPerUser: '',
  applicablePaymentMethod: ''
};

/** Nhan hien thi cho doi tuong duoc dung voucher. */
function audienceLabel(audience) {
  switch (audience) {
    case 'NEW': return 'Khách mới';
    case 'RETURNING': return 'Khách thân thiết';
    case 'VIP': return 'VIP';
    default: return 'Tất cả';
  }
}

function todayStr() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export default function Vouchers() {
  const [vouchers, setVouchers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(EMPTY);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');

  useEffect(() => { load(); }, []);

  async function load() {
    try {
      setError('');
      const data = await api.getVouchers();
      setVouchers(data);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  function openCreate() {
    setEditingId(null);
    setForm(EMPTY);
    setFormError('');
    setModalOpen(true);
  }

  function openEdit(v) {
    setEditingId(v.id);
    setForm({
      code: v.code,
      type: v.type,
      value: v.value,
      maxDiscount: v.maxDiscount ?? '',
      minOrder: v.minOrder ?? '',
      startDate: v.startDate,
      endDate: v.endDate,
      quantity: v.quantity ?? '',
      active: v.active,
      description: v.description || '',
      name: v.name || '',
      audience: v.audience || 'ALL',
      usageLimitPerUser: v.usageLimitPerUser ?? '',
      applicablePaymentMethod: v.applicablePaymentMethod || ''
    });
    setFormError('');
    setModalOpen(true);
  }

  async function handleSave(e) {
    e.preventDefault();
    setFormError('');
    setSaving(true);
    try {
      const payload = {
        code: form.code,
        type: form.type,
        value: Number(form.value),
        maxDiscount: form.maxDiscount ? Number(form.maxDiscount) : null,
        minOrder: form.minOrder ? Number(form.minOrder) : null,
        startDate: form.startDate,
        endDate: form.endDate,
        quantity: form.quantity ? Number(form.quantity) : null,
        active: form.active,
        description: form.description || null,
        name: form.name || null,
        audience: form.audience || 'ALL',
        usageLimitPerUser: form.usageLimitPerUser ? Number(form.usageLimitPerUser) : null,
        applicablePaymentMethod: form.applicablePaymentMethod || null
      };
      if (editingId) await api.updateVoucher(editingId, payload);
      else await api.createVoucher(payload);
      setModalOpen(false);
      load();
    } catch (err) {
      setFormError(err.message);
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete(v) {
    if (!window.confirm(`Xoá mã giảm giá "${v.code}"?`)) return;
    try {
      setError('');
      await api.deleteVoucher(v.id);
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  function status(v) {
    const today = todayStr();
    if (!v.active) return { label: 'Tắt', cls: 'bg-bone-100 text-ink-soft' };
    if (v.endDate < today) return { label: 'Hết hạn', cls: 'bg-rose-100 text-rose-700' };
    if (v.quantity != null && v.usedCount >= v.quantity) return { label: 'Hết lượt', cls: 'bg-amber-brand/15 text-amber-deep' };
    return { label: 'Đang chạy', cls: 'bg-emerald-100 text-emerald-700' };
  }

  function displayValue(v) {
    if (v.type === 'PERCENT') return `${v.value}%`;
    return `${(v.value || 0).toLocaleString('vi-VN')} ₫`;
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between flex-wrap gap-3">
        <div>
          <h1 className="display text-2xl text-ink">Mã giảm giá</h1>
          <p className="text-sm text-ink-soft mt-1">{vouchers.length} mã khuyến mãi</p>
        </div>
        <button onClick={openCreate} className="bg-forest-800 hover:bg-forest-700 text-bone-50 px-4 py-2.5 rounded-card font-semibold text-sm shadow-sm transition-colors">
          + Tạo mã giảm giá
        </button>
      </div>

      {error && <div className="bg-rose-50 border border-rose-200 text-danger rounded-card p-4 text-sm">{error}</div>}

      <div className="bg-surface-raised rounded-card border border-line shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="bg-bone-100/60 text-ink-soft text-left">
                <th className="px-4 py-3 font-semibold">Mã</th>
                <th className="px-4 py-3 font-semibold">Đối tượng</th>
                <th className="px-4 py-3 font-semibold">Giảm giá</th>
                <th className="px-4 py-3 font-semibold">Đơn tối thiểu</th>
                <th className="px-4 py-3 font-semibold">Hiệu lực</th>
                <th className="px-4 py-3 font-semibold text-center">Lượt dùng</th>
                <th className="px-4 py-3 font-semibold">Trạng thái</th>
                <th className="px-4 py-3 font-semibold text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {vouchers.map(v => {
                const s = status(v);
                return (
                  <tr key={v.id} className="hairline hover:bg-bone-50/60">
                    <td className="px-4 py-3 font-mono text-xs font-bold text-forest-700">{v.code}</td>
                    <td className="px-4 py-3 text-ink-soft text-xs">{audienceLabel(v.audience)}</td>
                    <td className="px-4 py-3 font-semibold text-ink">
                      {displayValue(v)}
                      {v.type === 'PERCENT' && v.maxDiscount ? <span className="block text-xs text-ink-faint">tối đa {v.maxDiscount.toLocaleString('vi-VN')} ₫</span> : null}
                    </td>
                    <td className="px-4 py-3 text-ink-soft">{v.minOrder ? `${v.minOrder.toLocaleString('vi-VN')} ₫` : '-'}</td>
                    <td className="px-4 py-3 text-ink-soft text-xs">
                      {v.startDate} → {v.endDate}
                    </td>
                    <td className="px-4 py-3 text-center text-ink-soft">
                      {v.usedCount}{v.quantity != null ? `/${v.quantity}` : ''}
                    </td>
                    <td className="px-4 py-3">
                      <span className={`inline-flex px-2 py-1 rounded-full text-xs font-semibold ${s.cls}`}>{s.label}</span>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center justify-end gap-2">
                        <button onClick={() => openEdit(v)} className="px-3 py-1.5 rounded-control text-xs font-semibold bg-forest-100 hover:bg-forest-100 text-forest-800">Sửa</button>
                        <button onClick={() => handleDelete(v)} className="px-3 py-1.5 rounded-control text-xs font-semibold bg-rose-50 hover:bg-rose-100 text-rose-700">Xoá</button>
                      </div>
                    </td>
                  </tr>
                );
              })}
              {!loading && vouchers.length === 0 && (
                <tr><td colSpan={7} className="text-center text-ink-faint py-10">Chưa có mã giảm giá nào</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Create/Edit */}
      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={editingId ? 'Sửa mã giảm giá' : 'Tạo mã giảm giá'} width="max-w-2xl">
        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Mã giảm giá *</label>
              <input required value={form.code} onChange={e => setForm({ ...form, code: e.target.value.toUpperCase() })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm uppercase focus:ring-2 focus:ring-forest-500 focus:outline-none" placeholder="VD: TET10" />
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Loại</label>
              <select value={form.type} onChange={e => setForm({ ...form, type: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm bg-surface-raised focus:ring-2 focus:ring-forest-500 focus:outline-none">
                <option value="AMOUNT">Giảm theo số tiền</option>
                <option value="PERCENT">Giảm theo phần trăm</option>
              </select>
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">{form.type === 'PERCENT' ? 'Phần trăm giảm (%) *' : 'Số tiền giảm (₫) *'}</label>
              <input required type="number" min="0" value={form.value} onChange={e => setForm({ ...form, value: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" placeholder={form.type === 'PERCENT' ? '10' : '20000'} />
            </div>
            {form.type === 'PERCENT' && (
              <div>
                <label className="block text-sm font-semibold text-ink mb-1">Giảm tối đa (₫)</label>
                <input type="number" min="0" value={form.maxDiscount} onChange={e => setForm({ ...form, maxDiscount: e.target.value })}
                  className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" placeholder="50000" />
              </div>
            )}
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Đơn tối thiểu (₫)</label>
              <input type="number" min="0" value={form.minOrder} onChange={e => setForm({ ...form, minOrder: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" placeholder="100000" />
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Số lượng phát hành (để trống = không giới hạn)</label>
              <input type="number" min="0" value={form.quantity} onChange={e => setForm({ ...form, quantity: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" placeholder="100" />
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Ngày bắt đầu</label>
              <input required type="date" value={form.startDate} onChange={e => setForm({ ...form, startDate: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" />
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Ngày kết thúc</label>
              <input required type="date" value={form.endDate} onChange={e => setForm({ ...form, endDate: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" />
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Tên hiển thị</label>
              <input value={form.name} onChange={e => setForm({ ...form, name: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" placeholder="Giảm 20% cho khách thân thiết" />
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Đối tượng được dùng</label>
              <select value={form.audience} onChange={e => setForm({ ...form, audience: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none">
                <option value="ALL">Tất cả (khuyến mãi chung)</option>
                <option value="NEW">Khách mới</option>
                <option value="RETURNING">Khách thân thiết</option>
                <option value="VIP">VIP</option>
              </select>
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Lượt dùng mỗi người (trống = không giới hạn)</label>
              <input type="number" min="1" value={form.usageLimitPerUser} onChange={e => setForm({ ...form, usageLimitPerUser: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" placeholder="1" />
            </div>
            <div>
              <label className="block text-sm font-semibold text-ink mb-1">Chỉ dùng với thanh toán</label>
              <select value={form.applicablePaymentMethod} onChange={e => setForm({ ...form, applicablePaymentMethod: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none">
                <option value="">Mọi phương thức</option>
                <option value="COD">Khi nhận hàng (COD)</option>
                <option value="TRANSFER">Chuyển khoản</option>
              </select>
            </div>
            <div className="col-span-2">
              <label className="block text-sm font-semibold text-ink mb-1">Mô tả</label>
              <input value={form.description} onChange={e => setForm({ ...form, description: e.target.value })}
                className="w-full px-3 py-2 border border-line-strong rounded-control text-sm focus:ring-2 focus:ring-forest-500 focus:outline-none" placeholder="Khuyến mãi Tết..." />
            </div>
            <div className="col-span-2 flex items-center gap-2">
              <input type="checkbox" id="active" checked={form.active} onChange={e => setForm({ ...form, active: e.target.checked })}
                className="w-4 h-4" />
              <label htmlFor="active" className="text-sm text-ink">Kích hoạt mã</label>
            </div>
          </div>
          {formError && <div className="bg-rose-50 text-rose-700 text-sm rounded-control p-3">{formError}</div>}
          <div className="flex justify-end gap-3 pt-2">
            <button type="button" onClick={() => setModalOpen(false)} className="px-4 py-2 rounded-control text-sm font-semibold bg-bone-100 hover:bg-bone-200 text-ink">Huỷ</button>
            <button type="submit" disabled={saving} className="px-4 py-2 rounded-control text-sm font-semibold bg-forest-800 hover:bg-forest-700 text-bone-50 disabled:opacity-50">
              {saving ? 'Đang lưu...' : editingId ? 'Lưu thay đổi' : 'Tạo mã'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}