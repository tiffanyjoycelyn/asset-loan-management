import { useState } from 'react';
import { Alert, App, Descriptions, Form, Input, Modal, Space, Tag } from 'antd';
import { adminApi } from '../api/endpoints.js';
import { formatRange } from '../utils/format.js';
import { applyFieldErrors } from '../utils/forms.js';

/**
 * Pop-up setujui / tolak pengajuan beserta catatan admin.
 * Catatan wajib diisi saat menolak (alasan penolakan), opsional saat menyetujui.
 */
export default function DecisionModal({ loan, decision, conflictingPending = [], onClose, onDone }) {
  const { message } = App.useApp();
  const [form] = Form.useForm();
  const [saving, setSaving] = useState(false);
  const isReject = decision === 'reject';

  const handleOk = async () => {
    let values;
    try {
      values = await form.validateFields();
    } catch {
      return;
    }
    const note = (values.note || '').trim();
    setSaving(true);
    try {
      if (isReject) {
        await adminApi.rejectLoan(loan.id, note);
        message.success('Pengajuan ditolak.');
      } else {
        const result = await adminApi.approveLoan(loan.id, note || null);
        const autoRejected = result?.autoRejected?.length || 0;
        message.success(
          autoRejected > 0
            ? `Pengajuan disetujui. ${autoRejected} pengajuan lain yang bentrok otomatis ditolak.`
            : 'Pengajuan disetujui.',
        );
      }
      onDone();
    } catch (err) {
      if (!applyFieldErrors(form, err)) message.error(err.message);
      // Data sudah berubah (misal bentrok / sudah diproses admin lain): tutup & muat ulang tabel
      if (err.status === 409 || err.status === 404) onDone();
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      title={isReject ? 'Tolak Pengajuan' : 'Setujui Pengajuan'}
      okText={isReject ? 'Tolak' : 'Setujui'}
      okButtonProps={{ danger: isReject }}
      cancelText="Batal"
      onOk={handleOk}
      onCancel={onClose}
      confirmLoading={saving}
      maskClosable={!saving}
    >
      <Descriptions
        size="small"
        column={1}
        bordered
        style={{ marginBottom: 16 }}
        items={[
          { key: 'borrower', label: 'Peminjam', children: loan.borrower.fullName },
          { key: 'asset', label: 'Aset', children: `${loan.asset.name} (${loan.asset.assetCode})` },
          { key: 'dates', label: 'Tanggal', children: formatRange(loan.startDate, loan.endDate) },
          { key: 'purpose', label: 'Keperluan', children: <span className="pre-wrap">{loan.purpose}</span> },
        ]}
      />
      {!isReject && conflictingPending.length > 0 && (
        <Alert
          type="warning"
          showIcon
          style={{ marginBottom: 16 }}
          message={`${conflictingPending.length} pengajuan lain untuk aset ini pada tanggal yang bentrok akan otomatis ditolak`}
          description={
            <Space size={[4, 4]} wrap>
              {conflictingPending.map((other) => (
                <Tag key={other.id}>
                  {other.borrower.fullName}: {formatRange(other.startDate, other.endDate)}
                </Tag>
              ))}
            </Space>
          }
        />
      )}
      <Form form={form} layout="vertical" disabled={saving}>
        <Form.Item
          label={isReject ? 'Alasan penolakan' : 'Catatan (opsional)'}
          name="note"
          rules={[
            ...(isReject ? [{ required: true, whitespace: true, message: 'Catatan wajib diisi saat menolak' }] : []),
            { max: 500, message: 'Catatan maksimal 500 karakter' },
          ]}
        >
          <Input.TextArea
            rows={3}
            maxLength={500}
            showCount
            placeholder={
              isReject ? 'contoh: Aset sedang dipakai untuk acara kantor.' : 'contoh: Ambil di ruang IT lantai 2.'
            }
          />
        </Form.Item>
      </Form>
    </Modal>
  );
}
