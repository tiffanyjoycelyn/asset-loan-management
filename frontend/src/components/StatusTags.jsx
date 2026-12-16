import { Tag, Tooltip } from 'antd';
import { ASSET_STATUS, LOAN_STATUS } from '../utils/constants.js';

export function LoanStatusTag({ status, overdue }) {
  const config = LOAN_STATUS[status] || { label: status, color: 'default' };
  return (
    <>
      <Tag color={config.color}>{config.label}</Tag>
      {overdue && (
        <Tooltip title="Sudah melewati tanggal kembali tetapi belum ditandai dikembalikan">
          <Tag color="volcano">Terlambat</Tag>
        </Tooltip>
      )}
    </>
  );
}

export function AssetStatusTag({ status }) {
  const config = ASSET_STATUS[status] || { label: status, color: 'default' };
  return <Tag color={config.color}>{config.label}</Tag>;
}
