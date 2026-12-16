import { useState } from 'react';
import { Alert, App, Form, Input, Modal, Select } from 'antd';
import { adminApi } from '../api/endpoints.js';
import { ASSET_CODE_PATTERN, ASSET_STATUS_OPTIONS, CATEGORY_OPTIONS } from '../utils/constants.js';
import { applyFieldErrors } from '../utils/forms.js';

/**
 * Form pop-up tambah / ubah aset. Dirender hanya saat dibuka, sehingga form selalu bersih.
 */
export default function AssetFormModal({ asset, onClose, onSaved }) {
  const { message } = App.useApp();
  const [form] = Form.useForm();
  const [saving, setSaving] = useState(false);
  const isEdit = Boolean(asset);

  const initialValues = asset
    ? { name: asset.name, assetCode: asset.assetCode, category: asset.category, status: asset.status }
    : { status: 'AVAILABLE' };

  const handleOk = async () => {
    let values;
    try {
      values = await form.validateFields();
    } catch {
      return; // pesan validasi sudah tampil di form
    }
    const payload = {
      name: values.name.trim(),
      assetCode: values.assetCode.trim().toUpperCase(),
      category: values.category,
      status: values.status,
    };

    setSaving(true);
    try {
      if (isEdit) {
        await adminApi.updateAsset(asset.id, payload);
        message.success('Aset berhasil diperbarui.');
      } else {
        await adminApi.createAsset(payload);
        message.success('Aset berhasil ditambahkan.');
      }
      onSaved();
    } catch (err) {
      if (!applyFieldErrors(form, err)) message.error(err.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      title={isEdit ? 'Ubah Aset' : 'Tambah Aset'}
      okText={isEdit ? 'Simpan Perubahan' : 'Tambah Aset'}
      cancelText="Batal"
      onOk={handleOk}
      onCancel={onClose}
      confirmLoading={saving}
      maskClosable={!saving}
      width={520}
    >
      {isEdit && asset.currentLoan && (
        <Alert
          type="info"
          showIcon
          style={{ marginBottom: 16 }}
          message={`Aset ini sedang dipinjam oleh ${asset.currentLoan.borrowerName}.`}
        />
      )}
      <Form form={form} layout="vertical" initialValues={initialValues} disabled={saving}>
        <Form.Item
          label="Nama Aset"
          name="name"
          rules={[
            { required: true, whitespace: true, message: 'Nama aset wajib diisi' },
            { max: 100, message: 'Nama aset maksimal 100 karakter' },
          ]}
        >
          <Input placeholder="contoh: Laptop Lenovo ThinkPad T14" maxLength={100} showCount />
        </Form.Item>
        <Form.Item
          label="Kode Aset"
          name="assetCode"
          normalize={(value) => (value || '').toUpperCase()}
          extra="3–30 karakter: huruf, angka, atau tanda hubung. Contoh: LPT-004"
          rules={[
            { required: true, whitespace: true, message: 'Kode aset wajib diisi' },
            {
              pattern: ASSET_CODE_PATTERN,
              message: 'Kode aset 3–30 karakter, hanya huruf, angka, dan tanda hubung (-)',
            },
          ]}
        >
          <Input placeholder="LPT-004" maxLength={30} />
        </Form.Item>
        <Form.Item label="Kategori" name="category" rules={[{ required: true, message: 'Kategori wajib dipilih' }]}>
          <Select placeholder="Pilih kategori" options={CATEGORY_OPTIONS} />
        </Form.Item>
        <Form.Item
          label="Status Ketersediaan"
          name="status"
          rules={[{ required: true, message: 'Status ketersediaan wajib dipilih' }]}
          extra="Hanya aset berstatus Tersedia yang dapat diajukan oleh user."
        >
          <Select options={ASSET_STATUS_OPTIONS} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
