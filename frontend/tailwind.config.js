export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'BlinkMacSystemFont', 'Segoe UI', 'Roboto', 'sans-serif'],
        display: ['Plus Jakarta Sans', 'Inter', 'system-ui', 'sans-serif'],
        mono: ['JetBrains Mono', 'ui-monospace', 'SFMono-Regular', 'Menlo', 'monospace'],
      },
      colors: {
        brand: {
          DEFAULT: '#0F5C6E',
          hover: '#0B4A59',
          subtle: '#F0F7F9',
          border: '#CBE2E7',
        },
      },
      boxShadow: {
        card: '0 2px 12px -3px rgba(15, 23, 42, 0.06), 0 1px 3px 0 rgba(15, 23, 42, 0.04)',
        lift: '0 14px 28px -8px rgba(15, 92, 110, 0.14), 0 4px 10px -2px rgba(15, 23, 42, 0.05)',
      },
    },
  },
  plugins: [],
}
