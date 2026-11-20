import { defineConfig } from 'vite';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';

const __filename = fileURLToPath(import.meta.url);
const __dirname = dirname(__filename);

export default defineConfig({
  resolve: {
    alias: {
      '@core': resolve(__dirname, 'src/core'),
      '@eval': resolve(__dirname, 'src/eval'),
      '@ui': resolve(__dirname, 'src/ui')
    }
  },
  server: {
    port: 5173,
    host: true
  }
});
