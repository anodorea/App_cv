import { defineConfig, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';
import { VitePWA } from 'vite-plugin-pwa';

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
  plugins: [
    stubUnusedJsPdfDeps,
    react(),
    tailwindcss(),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: [
        'icon.svg',
        'apple-touch-icon.png',
        'pwa-192x192.png',
        'pwa-512x512.png',
      ],
      manifest: {
        name: 'Diario CV Torino',
        short_name: 'Diario CV',
        description: 'Diario operativo offline per volontari soccorritori 118',
        theme_color: '#111412',
        background_color: '#111412',
        display: 'standalone',
        orientation: 'portrait',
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
            src: 'pwa-512x512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'maskable',
          },
        ],
      },
      workbox: {
        globPatterns: ['**/*.{js,css,html,ico,png,svg,woff2}'],
        cleanupOutdatedCaches: true,
        clientsClaim: true,
        skipWaiting: true,
      },
    }),
  ],
});
