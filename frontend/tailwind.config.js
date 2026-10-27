/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        canvas: '#f8fafc',
        surface: '#ffffff',
        ink: '#0f172a',
        muted: '#64748b',
        border: '#e2e8f0',
        primary: '#2563eb',
        success: '#15803d',
        warning: '#b45309',
        danger: '#b91c1c',
        navy: '#0e223a',
        mist: '#f4f8fd',
        blue: {
          DEFAULT: '#1769ef',
          50: '#eff6ff', 100: '#dbeafe', 200: '#bfdbfe',
          300: '#93c5fd', 400: '#60a5fa', 500: '#3b82f6',
          600: '#2563eb', 700: '#1d4ed8', 800: '#1e40af', 900: '#1e3a8a',
        },
        brand: {
          50: '#f0fdfa',
          100: '#ccfbf1',
          500: '#0f766e',
          600: '#0d655f',
          700: '#115e59',
          900: '#134e4a',
        },
      },
      boxShadow: {
        card: '0 1px 3px rgba(15, 23, 42, 0.08), 0 1px 2px rgba(15, 23, 42, 0.04)',
      },
    },
  },
  plugins: [],
};
