export default {
  content: ["./index.html", "./src/**/*.{js,jsx}"],
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        midnight: '#0B0A1F',
        cream: '#FFF7ED',
        crimson: '#FF2D55',
        magenta: '#C026D3',
        gold: '#FFB020',
        teal: '#14B8A6',
        blood: {
          a_pos: '#E63946',
          a_neg: '#D62828',
          b_pos: '#F77F00',
          b_neg: '#FCBF49',
          ab_pos: '#06D6A0',
          ab_neg: '#118AB2',
          o_pos: '#8338EC',
          o_neg: '#3A0CA3'
        }
      },
      fontFamily: {
        sora: ['Sora', 'sans-serif'],
        inter: ['Inter', 'sans-serif']
      },
      borderRadius: {
        '4xl': '2rem',
        '5xl': '2.5rem'
      },
      animation: {
        'pulse-slow': 'pulse 3s cubic-bezier(0.4, 0, 0.6, 1) infinite',
        'float': 'float 6s ease-in-out infinite',
        'shimmer': 'shimmer 2s linear infinite'
      },
      keyframes: {
        float: {
          '0%, 100%': { transform: 'translateY(0px)' },
          '50%': { transform: 'translateY(-20px)' }
        },
        shimmer: {
          '0%': { backgroundPosition: '-1000px 0' },
          '100%': { backgroundPosition: '1000px 0' }
        }
      }
    }
  },
  plugins: []
}
