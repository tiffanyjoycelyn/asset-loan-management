import { useState } from 'react';
import { Alert, App, Col, DatePicker, Form, Input, Modal, Row, Space, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { userApi } from '../api/endpoints.js';
import { CATEGORY_LABELS, LOAN_RULES } from '../utils/constants.js';
import { API_DATE_FORMAT, DATE_FORMAT, findClash, formatRange } from '../utils/format.js';
import { applyFieldErrors } from '../utils/forms.js';

/**
 * Form pop-up pengajuan peminjaman. Semua aturan dicek di sini untuk UX yang cepat,
 * lalu dicek ulang di backend (sumber kebenaran).
 */
export default function LoanRequestModal({ asset, onClose, onSubmitted }) {
  const { message } = App.useApp();
  const [form] = Form.useForm();
  const [saving, setSaving] = useState(false);
  const today = dayjs().startOf('day');
  const latestStart = today.add(LOAN_RULES.maxAdvanceDays, 'day');

  const disabledStartDate = (current) =>
    Boolean(current) && (current.isBefore(today, 'day') || current.isAfter(latestStart, 'day'));

  const disabledEndDate = (current) => {
    if (!current) return false;
    const start = form.getFieldValue('startDate') || today;
    return current.isBefore(start, 'day') || current.isAfter(start.add(LOAN_RULES.maxDurationDays - 1, 'day'), 'day');
  };

  const validateEndDate = ({ getFieldValue }) => ({
    validator(_, value) {
      const start = getFieldValue('startDate');
      if (!value || !start) return Promise.resolve();
      const startDay = start.startOf('day');
      const endDay = value.startOf('day');
      if (endDay.isBefore(startDay, 'day')) {
        return Promise.reject(new Error('Tanggal kembali tidak boleh lebih awal dari tanggal pinjam.'));
      }
      if (endDay.diff(startDay, 'day') + 1 > LOAN_RULES.maxDurationDays) {
        return Promise.reject(new Error(`Lama peminjaman maksimal ${LOAN_RULES.maxDurationDays} hari.`));
      }
      const clash = findClash(asset.bookedRanges, startDay, endDay);
      if (clash) {
        return Promise.reject(
          new Error(`Bentrok dengan jadwal peminjaman ${formatRange(clash.startDate, clash.endDate)}.`),
        );
      }
      return Promise.resolve();
    },
  });

  const handleOk = async () => {
    let values;
    try {
      values = await form.validateFields();
    } catch {
      return;
    }
    setSaving(true);
    try {
      await userApi.createLoan({
        assetId: asset.id,
        startDate: values.startDate.format(API_DATE_FORMAT),
        endDate: values.endDate.format(API_DATE_FORMAT),
        purpose: values.purpose.trim(),
      });
      message.success('Pengajuan berhasil dikirim. Silakan tunggu persetujuan admin.');
      onSubmitted();
    } catch (err) {
      if (!applyFieldErrors(form, err)) message.error(err.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open
      title="Ajukan Peminjaman"
      okText="Kirim Pengajuan"
      cancelText="Batal"
      onOk={handleOk}
      onCancel={onClose}
      confirmLoading={saving}
      maskClosable={!saving}
      width={560}
    >
      <div className="asset-summary">
        <Typography.Text strong>{asset.name}</Typography.Text>
        <Space size={6}>
          <Tag>{asset.assetCode}</Tag>
          <Tag>{CATEGORY_LABELS[asset.category] || asset.category}</Tag>
        </Space>
      </div>

      {asset.bookedRanges.length > 0 && (
        <Alert
          type="warning"
          showIcon
          style={{ marginBottom: 16 }}
          message="Tanggal berikut sudah terpakai"
          description={
            <Space size={[4, 4]} wrap>
              {asset.bookedRanges.map((range) => (
                <Tag key={`${range.startDate}-${range.endDate}`} color={range.overdue ? 'volcano' : 'default'}>
                  {formatRange(range.startDate, range.endDate)}
                  {range.overdue ? ' (belum dikembalikan)' : ''}
                </Tag>
              ))}
            </Space>
          }
        />
      )}

      <Form form={form} layout="vertical" disabled={saving}>
        <Row gutter={12}>
          <Col xs={24} sm={12}>
            <Form.Item
              label="Tanggal Pinjam"
              name="startDate"
              rules={[{ required: true, message: 'Tanggal pinjam wajib diisi' }]}
            >
              <DatePicker
                format={DATE_FORMAT}
                disabledDate={disabledStartDate}
                style={{ width: '100%' }}
                placeholder="Pilih tanggal"
                onChange={() => {
                  if (form.getFieldValue('endDate')) form.validateFields(['endDate']).catch(() => {});
                }}
              />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item
              label="Tanggal Kembali"
              name="endDate"
              dependencies={['startDate']}
              rules={[{ required: true, message: 'Tanggal kembali wajib diisi' }, validateEndDate]}
            >
              <DatePicker
                format={DATE_FORMAT}
                disabledDate={disabledEndDate}
                style={{ width: '100%' }}
                placeholder="Pilih tanggal"
              />
            </Form.Item>
          </Col>
        </Row>
        <Form.Item
          label="Keperluan"
          name="purpose"
          rules={[
            { required: true, whitespace: true, message: 'Keperluan wajib diisi' },
            {
              validator: (_, value) =>
                !value || value.trim().length >= LOAN_RULES.minPurposeLength
                  ? Promise.resolve()
                  : Promise.reject(new Error(`Keperluan minimal ${LOAN_RULES.minPurposeLength} karakter.`)),
            },
            { max: LOAN_RULES.maxPurposeLength, message: `Keperluan maksimal ${LOAN_RULES.maxPurposeLength} karakter` },
          ]}
        >
          <Input.TextArea
            rows={3}
            maxLength={LOAN_RULES.maxPurposeLength}
            showCount
            placeholder="contoh: Presentasi produk ke klien PT ABC di Surabaya"
          />
        </Form.Item>
      </Form>
    </Modal>
  );
}
