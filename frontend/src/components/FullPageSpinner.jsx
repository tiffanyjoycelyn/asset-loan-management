import { Spin } from 'antd';

export default function FullPageSpinner() {
  return (
    <div className="full-page-center">
      <Spin size="large" />
    </div>
  );
}
