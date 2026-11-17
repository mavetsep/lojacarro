import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/auth': 'http://localhost:8080',
      '/carros': 'http://localhost:8080',
      '/usuarios': 'http://localhost:8080',
      '/test-drives': 'http://localhost:8080',
      '/vendas': 'http://localhost:8080',
      '/contabilidade': 'http://localhost:8080',
      '/adm': 'http://localhost:8080',
      '/logs': 'http://localhost:8081'
    }
  }
})
