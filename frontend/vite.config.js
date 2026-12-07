import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

const api = process.env.API_URL || 'http://localhost:8080'
const logs = process.env.LOGS_URL || 'http://localhost:8081'

export default defineConfig({
  base: './',   // arquivos com caminho relativo: funciona na raiz ou em um subdiretorio
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/auth': api,
      '/carros': api,
      '/usuarios': api,
      '/test-drives': api,
      '/vendas': api,
      '/contabilidade': api,
      '/adm': api,
      '/logs': logs
    }
  }
})
