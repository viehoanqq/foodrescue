import { Tag } from 'antd';

export function StatusTag({ meta, value }) {
  const item = meta?.[value];
  return <Tag color={item?.color || 'default'}>{item?.label || value || 'Không rõ'}</Tag>;
}
