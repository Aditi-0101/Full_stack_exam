/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        canvas: '#0b0e14',
        surface: '#121722',
        elevated: '#181f2e',
        border: '#252e42',
        accent: {
          DEFAULT: '#1db954',
          hover: '#1ed760',
          muted: 'rgba(29, 185, 84, 0.14)',
        },
        indigo: {
          pulse: '#5865f2',
        },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'BlinkMacSystemFont', 'Segoe UI', 'sans-serif'],
        mono: ['JetBrains Mono', 'ui-monospace', 'SFMono-Regular', 'monospace'],
      },
    },
  },
  plugins: [],
};
