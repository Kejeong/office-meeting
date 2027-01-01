import react from '@vitejs/plugin-react';
import { defineConfig, loadEnv } from 'vite';

export default defineConfig(({ mode }) => ({
  plugins: [react()],
  server: {
    // 화면은 같은 주소의 /api로 요청하고, 여기서 API 서버로 넘긴다. 그래서 서버에 CORS 설정이 필요 없다
    proxy: {
      '/api': loadEnv(mode, '.', 'API_').API_URL ?? 'http://localhost:8080',
    },
  },
}));
