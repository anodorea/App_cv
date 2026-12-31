import { defineConfig, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';
import { VitePWA } from 'vite-plugin-pwa';
import pkg from './package.json' with { type: 'json' };

const buildDateIso = new Date().toISOString().slice(0, 10);

const stubUnusedJsPdfDeps: Plugin = {
  name: 'stub-unused-jspdf-deps',
  enforce: 'pre',
  resolveId(id) {
    if (id === 'canvg' || id === 'dompurify' || id === 'html2canvas') {
      return '\0unused-jspdf-dep';
    }
    return null;
  },
  load(id) {
    if (id === '\0unused-jspdf-dep') {
      return 'export default {};';
    }
    return null;
  },
};

export default defineConfig({
  base: './',
  define: {
    __APP_VERSION__: JSON.stringify(pkg.version),
    __APP_BUILD_DATE__: JSON.stringify(buildDateIso),
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks: {
          'vendor-react': ['react', 'react-dom'],
          'vendor-dexie': ['dexie', 'dexie-react-hooks'],
          'vendor-icons': ['lucide-react'],
        },
      },
    },
  },
  plugins: [
    stubUnusedJsPdfDeps,
    react(),
    tailwindcss(),
    VitePWA({
      registerType: 'prompt',
      includeManifestIcons: false,
      manifest: {
        name: 'InGuardia',
        short_name: 'InGuardia',
        description: 'Diario operativo offline per volontari soccorritori 118',
        theme_color: '#111412',
        background_color: '#111412',
        display: 'standalone',
        id: './',
        start_url: './',
        scope: './',
        lang: 'it',
        icons: [
          {
            src: 'pwa-192x192.png',
            sizes: '192x192',
            type: 'image/png',
            purpose: 'any',
          },
          {
            src: 'pwa-512x512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'any',
          },
          {
            src: 'pwa-192x192-maskable.png',
            sizes: '192x192',
            type: 'image/png',
            purpose: 'maskable',
          },
          {
            src: 'pwa-512x512-maskable.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'maskable',
          },
        ],
      },
      workbox: {
        globPatterns: ['**/*.{js,css,html,ico,png,svg,woff2}'],
        cleanupOutdatedCaches: true,
      },
    }),
  ],
});
