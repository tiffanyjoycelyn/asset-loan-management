import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  App,
  Badge,
  Button,
  Card,
  Col,
  Input,
  Popconfirm,
  Row,
  Segmented,
  Space,
  Statistic,
  Table,
  Tabs,
  Tooltip,
  Typography,
} from 'antd';
import {
  CheckOutlined,
  CloseOutlined,
  DeleteOutlined,
  EditOutlined,
  PlusOutlined,
  ReloadOutlined,
  RollbackOutlined,
  SearchOutlined,
} from '@ant-design/icons';
import { adminApi } from '../api/endpoints.js';
import AppLayout from '../components/AppLayout.jsx';
import AssetFormModal from '../components/AssetFormModal.jsx';
import DecisionModal from '../components/DecisionModal.jsx';
import { AssetStatusTag, LoanStatusTag } from '../components/StatusTags.jsx';
import { ASSET_STATUS, CATEGORY_LABELS, LOAN_STATUS } from '../utils/constants.js';
import { formatDate, formatDateTime, formatRange } from '../utils/format.js';

const STATUS_ORDER = { PENDING: 0, APPROVED: 1, REJECTED: 2, RETURNED: 3 };

/** Pengajuan PENDING lain untuk aset yang sama dengan tanggal bentrok (akan ditolak otomatis jika ini disetujui). */
function findConflictingPending(loans, target) {
  return loans.filter(
    (other) =>
      other.id !== target.id &&
      other.status === 'PENDING' &&
      other.asset.id === target.asset.id &&
      other.startDate <= target.endDate &&
      other.endDate >= target.startDate,
  );
}

export default function AdminPage() {
  const { message } = App.useApp();

  const [assets, setAssets] = useState([]);
  const [loans, setLoans] = useState([]);
  const [loadingAssets, setLoadingAssets] = useState(true);
  const [loadingLoans, setLoadingLoans] = useState(true);
  const [assetSearch, setAssetSearch] = useState('');
  const [loanFilter, setLoanFilter] = useState('ALL');
  const [assetModal, setAssetModal] = useState(null); // { asset } | null
  const [decisionModal, setDecisionModal] = useState(null); // { loan, decision } | null
  const [busyId, setBusyId] = useState(null);

  const loadAssets = useCallback(async () => {
    setLoadingAssets(true);
    try {
      setAssets(await adminApi.listAssets());
    } catch (err) {
      if (err.status !== 401) message.error(err.message);
    } finally {
      setLoadingAssets(false);
    }
  }, [message]);

  const loadLoans = useCallback(async () => {
    setLoadingLoans(true);
    try {
      setLoans(await adminApi.listLoans());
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

  // ------------------------------------------------------------------ aksi

  const handleDeleteAsset = async (asset) => {
    setBusyId(`asset-${asset.id}`);
    try {
      await adminApi.deleteAsset(asset.id);
      message.success('Aset berhasil dihapus.');
      loadAssets();
    } catch (err) {
      message.error(err.message);
    } finally {
      setBusyId(null);
    }
  };

  const handleMarkReturned = async (loan) => {
    setBusyId(`loan-${loan.id}`);
    try {
      await adminApi.markReturned(loan.id);
      message.success('Aset ditandai sudah dikembalikan.');
    } catch (err) {
      message.error(err.message);
    } finally {
      setBusyId(null);
      reloadAll();
    }
  };

  // ------------------------------------------------------------------ data turunan

  const stats = useMemo(
    () => ({
      totalAssets: assets.length,
      borrowedNow: assets.filter((asset) => asset.currentLoan).length,
      pending: loans.filter((loan) => loan.status === 'PENDING').length,
      overdue: loans.filter((loan) => loan.overdue).length,
    }),
    [assets, loans],
  );

  const filteredAssets = useMemo(() => {
    const keyword = assetSearch.trim().toLowerCase();
    if (!keyword) return assets;
    return assets.filter(
      (asset) => asset.name.toLowerCase().includes(keyword) || asset.assetCode.toLowerCase().includes(keyword),
    );
  }, [assets, assetSearch]);

  const filteredLoans = useMemo(() => {
    const list = loanFilter === 'ALL' ? loans : loans.filter((loan) => loan.status === loanFilter);
    // Yang menunggu keputusan ditampilkan paling atas
    return [...list].sort((a, b) => STATUS_ORDER[a.status] - STATUS_ORDER[b.status]);
  }, [loans, loanFilter]);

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

  // ------------------------------------------------------------------ kolom tabel

  const assetColumns = [
    { title: 'Kode', dataIndex: 'assetCode', width: 110, sorter: (a, b) => a.assetCode.localeCompare(b.assetCode) },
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
      title: 'Status',
      dataIndex: 'status',
      width: 120,
      render: (value) => <AssetStatusTag status={value} />,
      filters: Object.entries(ASSET_STATUS).map(([value, { label }]) => ({ value, text: label })),
      onFilter: (value, record) => record.status === value,
    },
    {
      title: 'Sedang Dipinjam',
      dataIndex: 'currentLoan',
      render: (current) =>
        current ? (
          <Space direction="vertical" size={0}>
            <Typography.Text>{current.borrowerName}</Typography.Text>
            <Typography.Text type={current.overdue ? 'danger' : 'secondary'} style={{ fontSize: 12 }}>
              s/d {formatDate(current.endDate)}
              {current.overdue ? ' (terlambat)' : ''}
            </Typography.Text>
          </Space>
        ) : (
          <Typography.Text type="secondary">-</Typography.Text>
        ),
    },
    {
      title: 'Aksi',
      key: 'actions',
      width: 120,
      align: 'center',
      render: (_, asset) => (
        <Space>
          <Tooltip title="Ubah">
            <Button icon={<EditOutlined />} size="small" onClick={() => setAssetModal({ asset })} />
          </Tooltip>
          <Popconfirm
            title="Hapus aset ini?"
            description={`${asset.name} (${asset.assetCode})`}
            okText="Hapus"
            cancelText="Batal"
            okButtonProps={{ danger: true }}
            onConfirm={() => handleDeleteAsset(asset)}
          >
            <Tooltip title="Hapus">
              <Button icon={<DeleteOutlined />} size="small" danger loading={busyId === `asset-${asset.id}`} />
            </Tooltip>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  const loanColumns = [
    {
      title: 'Diajukan',
      dataIndex: 'createdAt',
      width: 150,
      render: formatDateTime,
      sorter: (a, b) => a.createdAt.localeCompare(b.createdAt),
    },
    {
      title: 'Peminjam',
      key: 'borrower',
      width: 150,
      render: (_, loan) => loan.borrower.fullName,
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
      sorter: (a, b) => a.startDate.localeCompare(b.startDate),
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
    {
      title: 'Aksi',
      key: 'actions',
      width: 190,
      render: (_, loan) => {
        if (loan.status === 'PENDING') {
          return (
            <Space>
              <Button
                type="primary"
                size="small"
                icon={<CheckOutlined />}
                onClick={() => setDecisionModal({ loan, decision: 'approve' })}
              >
                Setujui
              </Button>
              <Button
                danger
                size="small"
                icon={<CloseOutlined />}
                onClick={() => setDecisionModal({ loan, decision: 'reject' })}
              >
                Tolak
              </Button>
            </Space>
          );
        }
        if (loan.status === 'APPROVED') {
          return (
            <Popconfirm
              title="Tandai aset sudah dikembalikan?"
              description={`${loan.asset.name} dari ${loan.borrower.fullName}`}
              okText="Ya, sudah kembali"
              cancelText="Batal"
              onConfirm={() => handleMarkReturned(loan)}
            >
              <Button size="small" icon={<RollbackOutlined />} loading={busyId === `loan-${loan.id}`}>
                Tandai Dikembalikan
              </Button>
            </Popconfirm>
          );
        }
        return <Typography.Text type="secondary">-</Typography.Text>;
      },
    },
  ];

  // ------------------------------------------------------------------ render

  const loansTab = (
    <Card
      title="Semua Pengajuan Peminjaman"
      extra={
        <Button icon={<ReloadOutlined />} onClick={reloadAll}>
          Muat Ulang
        </Button>
      }
    >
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
        scroll={{ x: 1200 }}
        pagination={{ pageSize: 10, showSizeChanger: false }}
        locale={{ emptyText: 'Belum ada pengajuan' }}
      />
    </Card>
  );

  const assetsTab = (
    <Card
      title="Daftar Aset"
      extra={
        <Space wrap>
          <Input
            allowClear
            prefix={<SearchOutlined />}
            placeholder="Cari nama / kode aset"
            value={assetSearch}
            onChange={(event) => setAssetSearch(event.target.value)}
            style={{ width: 220 }}
          />
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setAssetModal({ asset: null })}>
            Tambah Aset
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
        pagination={{ pageSize: 10, showSizeChanger: false }}
        locale={{ emptyText: 'Belum ada aset' }}
      />
    </Card>
  );

  return (
    <AppLayout title="Dashboard Admin" subtitle="Kelola aset dan proses pengajuan peminjaman">
      <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
        <Col xs={12} md={6}>
          <Card size="small">
            <Statistic title="Total Aset" value={stats.totalAssets} />
          </Card>
        </Col>
        <Col xs={12} md={6}>
          <Card size="small">
            <Statistic title="Sedang Dipinjam" value={stats.borrowedNow} />
          </Card>
        </Col>
        <Col xs={12} md={6}>
          <Card size="small">
            <Statistic title="Menunggu Persetujuan" value={stats.pending} valueStyle={{ color: '#d48806' }} />
          </Card>
        </Col>
        <Col xs={12} md={6}>
          <Card size="small">
            <Statistic
              title="Terlambat Dikembalikan"
              value={stats.overdue}
              valueStyle={{ color: stats.overdue ? '#cf1322' : undefined }}
            />
          </Card>
        </Col>
      </Row>

      <Tabs
        defaultActiveKey="loans"
        items={[
          {
            key: 'loans',
            label: (
              <Space size={6}>
                Pengajuan
                <Badge count={stats.pending} size="small" />
              </Space>
            ),
            children: loansTab,
          },
          { key: 'assets', label: 'Aset', children: assetsTab },
        ]}
      />

      {assetModal && (
        <AssetFormModal
          asset={assetModal.asset}
          onClose={() => setAssetModal(null)}
          onSaved={() => {
            setAssetModal(null);
            loadAssets();
          }}
        />
      )}

      {decisionModal && (
        <DecisionModal
          loan={decisionModal.loan}
          decision={decisionModal.decision}
          conflictingPending={findConflictingPending(loans, decisionModal.loan)}
          onClose={() => setDecisionModal(null)}
          onDone={() => {
            setDecisionModal(null);
            reloadAll();
          }}
        />
      )}
    </AppLayout>
  );
}
