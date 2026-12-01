import { useState } from 'react';
import { Button, Image, Space, Upload, message } from 'antd';
import { DeleteOutlined, UploadOutlined } from '@ant-design/icons';
import { catalogApi } from '../services/catalogApi';
import { resolveImageUrl } from '../utils/imageUrl';

const imageTypes = ['image/jpeg', 'image/png', 'image/webp'];
const maxFileSize = 5 * 1024 * 1024;

export default function CatalogImageUpload({ value, onChange, disabled = false }) {
  const [uploading, setUploading] = useState(false);

  function validateFile(file) {
    if (!imageTypes.includes(file.type)) {
      message.error('Chỉ nhận ảnh JPEG, PNG hoặc WebP');
      return Upload.LIST_IGNORE;
    }
    if (file.size > maxFileSize) {
      message.error('Ảnh không được vượt quá 5 MB');
      return Upload.LIST_IGNORE;
    }
    return true;
  }

  async function uploadFile({ file, onSuccess, onError }) {
    setUploading(true);
    try {
      const result = await catalogApi.uploadImage(file);
      onChange?.(result.imageUrl);
      onSuccess?.(result);
      message.success('Đã tải ảnh lên');
    } catch (failure) {
      onError?.(failure);
      message.error(failure.message || 'Không tải được ảnh');
    } finally {
      setUploading(false);
    }
  }

  return <Space direction="vertical" size="small">
    <Upload accept="image/jpeg,image/png,image/webp" maxCount={1} showUploadList={false}
      beforeUpload={validateFile} customRequest={uploadFile} disabled={disabled}>
      <Button icon={<UploadOutlined />} loading={uploading} disabled={disabled}>
        {value ? 'Đổi ảnh' : 'Chọn ảnh'}
      </Button>
    </Upload>
    {value && <Space align="start">
      <Image src={resolveImageUrl(value)} alt="Ảnh đã chọn" width={144} height={96}
        style={{ objectFit: 'cover', borderRadius: 8 }} />
      <Button type="text" danger icon={<DeleteOutlined />} disabled={disabled || uploading}
        onClick={() => onChange?.(null)}>Gỡ ảnh</Button>
    </Space>}
    <small>JPEG, PNG hoặc WebP · tối đa 5 MB</small>
  </Space>;
}
