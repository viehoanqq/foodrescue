import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', 'FOODRESCUE_API_GATEWAY');
  const apiGateway = process.env.FOODRESCUE_API_GATEWAY
    || env.FOODRESCUE_API_GATEWAY
    || 'http://localhost:8080';
  const proxyToApiGateway = () => ({
    target: apiGateway,
    changeOrigin: true,
    configure: (proxy) => {
      proxy.on('proxyReq', (proxyRequest) => proxyRequest.removeHeader('origin'));
    },
  });

  return {
    define: {
      'import.meta.env.VITE_GOOGLE_CLIENT_ID': JSON.stringify(loadEnv(mode, '..', 'GOOGLE_CLIENT_ID').GOOGLE_CLIENT_ID || ''),
    },
    plugins: [react()],
    server: {
      port: 5173,
      proxy: {
        '/api': proxyToApiGateway(),
        '/uploads': proxyToApiGateway(),
      },
    },
  };
});
