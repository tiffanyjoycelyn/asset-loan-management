import { useCallback, useEffect, useMemo, useState } from 'react';
import { App, Button, Card, Input, Segmented, Space, Table, Tag, Tooltip, Typography } from 'antd';
import { ReloadOutlined, SearchOutlined, SendOutlined } from '@ant-design/icons';
import { userApi } from '../api/endpoints.js';
import AppLayout from '../components/AppLayout.jsx';
import LoanRequestModal from '../components/LoanRequestModal.jsx';
import { LoanStatusTag } from '../components/StatusTags.jsx';
import { CATEGORY_LABELS, LOAN_STATUS } from '../utils/constants.js';
import { formatDateTime, formatRange } from '../utils/format.js';

export default function UserPage() {
  const { message } = App.useApp();

  const [assets, setAssets] = useState([]);
  const [loans, setLoans] = useState([]);
  const [loadingAssets, setLoadingAssets] = useState(true);
  const [loadingLoans, setLoadingLoans] = useState(true);
  const [search, setSearch] = useState('');
  const [loanFilter, setLoanFilter] = useState('ALL');
  const [requestAsset, setRequestAsset] = useState(null);

  const loadAssets = useCallback(async () => {
    setLoadingAssets(true);
    try {
      setAssets(await userApi.listAvailableAssets());
    } catch (err) {
      if (err.status !== 401) message.error(err.message);
    } finally {
      setLoadingAssets(false);
    }
  }, [message]);

  const loadLoans = useCallback(async () => {
    setLoadingLoans(true);
    try {
      setLoans(await userApi.listMyLoans());
    } catch (err) {
      if (err.status !== 401) message.error(err.message);
    } finally {
      setLoadingLoans(false);
    }
  }, [message]);

  const reloadAll = useCallback(() => {
    loadAssets();
    loadLoans();
  }, [loadAssets, loadLoans]);

  useEffect(() => {
    reloadAll();
  }, [reloadAll]);

  const filteredAssets = useMemo(() => {
    const keyword = search.trim().toLowerCase();
    if (!keyword) return assets;
    return assets.filter(
      (asset) =>
        asset.name.toLowerCase().includes(keyword) ||
        asset.assetCode.toLowerCase().includes(keyword) ||
        (CATEGORY_LABELS[asset.category] || '').toLowerCase().includes(keyword),
    );
  }, [assets, search]);

  const filteredLoans = useMemo(
    () => (loanFilter === 'ALL' ? loans : loans.filter((loan) => loan.status === loanFilter)),
    [loans, loanFilter],
  );

  const loanFilterOptions = useMemo(
    () => [
      { value: 'ALL', label: `Semua (${loans.length})` },
      ...Object.entries(LOAN_STATUS).map(([value, { label }]) => ({
        value,
        label: `${label} (${loans.filter((loan) => loan.status === value).length})`,
      })),
    ],
    [loans],
  );

  const assetColumns = [
    { title: 'Kode', dataIndex: 'assetCode', width: 110 },
    { title: 'Nama Aset', dataIndex: 'name', sorter: (a, b) => a.name.localeCompare(b.name) },
    {
      title: 'Kategori',
      dataIndex: 'category',
      width: 120,
      render: (value) => CATEGORY_LABELS[value] || value,
      filters: Object.entries(CATEGORY_LABELS).map(([value, text]) => ({ value, text })),
      onFilter: (value, record) => record.category === value,
    },
    {
      title: 'Ketersediaan',
      key: 'availability',
      width: 150,
      render: (_, asset) =>
        asset.currentlyBorrowed ? <Tag color="orange">Sedang dipinjam</Tag> : <Tag color="green">Tersedia</Tag>,
    },
    {
      title: 'Jadwal Terpakai',
      dataIndex: 'bookedRanges',
      render: (ranges) =>
        ranges.length === 0 ? (
          <Typography.Text type="secondary">Belum ada</Typography.Text>
        ) : (
          <Space size={[4, 4]} wrap>
            {ranges.map((range) => (
              <Tooltip
                key={`${range.startDate}-${range.endDate}`}
                title={range.overdue ? 'Belum dikembalikan, tidak dapat diajukan sampai aset kembali' : undefined}
              >
                <Tag color={range.overdue ? 'volcano' : 'default'}>{formatRange(range.startDate, range.endDate)}</Tag>
              </Tooltip>
            ))}
          </Space>
        ),
    },
    {
      title: 'Aksi',
      key: 'actions',
      width: 110,
      align: 'center',
      render: (_, asset) => (
        <Button type="primary" size="small" icon={<SendOutlined />} onClick={() => setRequestAsset(asset)}>
          Ajukan
        </Button>
      ),
    },
  ];

  const loanColumns = [
    {
      title: 'Diajukan',
      dataIndex: 'createdAt',
      width: 160,
      render: formatDateTime,
    },
    {
      title: 'Aset',
      key: 'asset',
      render: (_, loan) => (
        <Space direction="vertical" size={0}>
          <Typography.Text>{loan.asset.name}</Typography.Text>
          <Typography.Text type="secondary" style={{ fontSize: 12 }}>
            {loan.asset.assetCode}
          </Typography.Text>
        </Space>
      ),
    },
    {
      title: 'Tanggal Pinjam – Kembali',
      key: 'dates',
      width: 210,
      render: (_, loan) => formatRange(loan.startDate, loan.endDate),
    },
    { title: 'Keperluan', dataIndex: 'purpose', ellipsis: true },
    {
      title: 'Status',
      dataIndex: 'status',
      width: 150,
      render: (status, loan) => <LoanStatusTag status={status} overdue={loan.overdue} />,
    },
    {
      title: 'Catatan Admin',
      dataIndex: 'adminNote',
      ellipsis: true,
      render: (note) => note || <Typography.Text type="secondary">-</Typography.Text>,
    },
  ];

  return (
    <AppLayout title="Peminjaman Aset" subtitle="Ajukan peminjaman aset kantor dan pantau status pengajuan Anda">
      <Space direction="vertical" size={16} style={{ width: '100%' }}>
        <Card
          title="Aset Tersedia"
          extra={
            <Space wrap>
              <Input
                allowClear
                prefix={<SearchOutlined />}
                placeholder="Cari aset"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                style={{ width: 200 }}
              />
              <Button icon={<ReloadOutlined />} onClick={reloadAll}>
                Muat Ulang
              </Button>
            </Space>
          }
        >
          <Table
            rowKey="id"
            columns={assetColumns}
            dataSource={filteredAssets}
            loading={loadingAssets}
            scroll={{ x: 860 }}
            pagination={{ pageSize: 8, showSizeChanger: false }}
            locale={{ emptyText: 'Tidak ada aset yang tersedia saat ini' }}
          />
        </Card>

        <Card title="Riwayat Pengajuan Saya">
          <Segmented
            options={loanFilterOptions}
            value={loanFilter}
            onChange={setLoanFilter}
            style={{ marginBottom: 16, maxWidth: '100%', overflowX: 'auto' }}
          />
          <Table
            rowKey="id"
            columns={loanColumns}
            dataSource={filteredLoans}
            loading={loadingLoans}
            scroll={{ x: 900 }}
            pagination={{ pageSize: 8, showSizeChanger: false }}
            locale={{ emptyText: 'Anda belum pernah mengajukan peminjaman' }}
          />
        </Card>
      </Space>

      {requestAsset && (
        <LoanRequestModal
          asset={requestAsset}
          onClose={() => setRequestAsset(null)}
          onSubmitted={() => {
            setRequestAsset(null);
            reloadAll();
          }}
        />
      )}
    </AppLayout>
  );
}
