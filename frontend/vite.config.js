import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'
import { createHtmlPlugin } from 'vite-plugin-html'
import { minify } from 'rolldown/utils'
import path from 'path'
import { fileURLToPath } from 'url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))

function httpsEnforcementPlugin(env) {
  return {
    name: 'goldenhour-https-enforcement',
    configResolved(config) {
      if (config.command !== 'build') return
      const apiUrl = (env.VITE_API_URL || '').trim()
      const wsUrl = (env.VITE_WS_URL || '').trim()
      const requireUrls = env.VERCEL === '1' || env.REQUIRE_PROD_URLS === 'true'

      if (apiUrl && !apiUrl.startsWith('https://')) {
        throw new Error(`Production build rejected: VITE_API_URL must start with https:// (got "${apiUrl}")`)
      }
      if (wsUrl && !wsUrl.startsWith('wss://')) {
        throw new Error(`Production build rejected: VITE_WS_URL must start with wss:// (got "${wsUrl}")`)
      }
      if (requireUrls && (!apiUrl || !wsUrl)) {
        throw new Error('Production build rejected: VITE_API_URL (https://) and VITE_WS_URL (wss://) must both be set')
      }
    },
  }
}

function dropConsoleProdPlugin() {
  return {
    name: 'goldenhour-drop-console-prod',
    apply: 'build',
    async renderChunk(code, chunk) {
      if (!chunk.fileName.endsWith('.js') && !chunk.fileName.endsWith('.mjs')) {
        return null
      }
      const result = await minify(chunk.fileName, code, {
        compress: {
          dropConsole: true,
          dropDebugger: true,
        },
        mangle: false,
      })
      return { code: result.code, map: null }
    },
  }
}

export default defineConfig(({ mode }) => {
  const loaded = loadEnv(mode, __dirname, '')
  const env = { ...loaded, ...process.env }

  // Production URL for Open Graph (use env var or default)
  const productionUrl = env.VITE_PUBLIC_URL || 'https://goldenhour-blood-donor-matching-sys.vercel.app'

  return {
    plugins: [
      react(),
      createHtmlPlugin({
        inject: {
          data: {
            ogTitle: 'GoldenHour — Every Drop Counts. Every Second Matters.',
            ogDescription: 'GoldenHour connects blood donors with people in need through a reliable blood donor matching platform. Discover donors, create blood requests, and connect with participating hospitals.',
            ogImage: `${productionUrl}/og-image.png`,
            ogUrl: productionUrl,
          },
        },
      }),
      httpsEnforcementPlugin(env),
      dropConsoleProdPlugin()
    ],
    resolve: {
      alias: {
        '@testing-library/react': path.resolve(__dirname, 'src/test/test-utils.jsx'),
      },
    },
    server: {
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': {
          target: 'http://127.0.0.1:8080',
          changeOrigin: true,
          secure: false,
        },
        '/ws': {
          target: 'http://127.0.0.1:8080',
          ws: true,
          changeOrigin: true,
        },
      },
    },
    build: {
      sourcemap: false,
    },
    test: {
      environment: 'jsdom',
      globals: true,
      setupFiles: [path.resolve(__dirname, 'src/test/setup.js')],
      include: ['src/**/*.{test,spec}.{js,jsx,ts,tsx}'],
      exclude: ['node_modules', 'tests/**'],
    },
  }
})