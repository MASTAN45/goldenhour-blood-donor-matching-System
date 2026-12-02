// validate-env.js - Build-time environment validation
// This script runs before the build to ensure required environment variables are set

const requiredVars = ['VITE_API_URL'];

const missing = requiredVars.filter(v => !process.env[v]);

if (missing.length > 0) {
  console.error('\n❌ Build Error: Missing required environment variables:');
  missing.forEach(v => {
    console.error(`   - ${v}`);
  });
  console.error('\nSet these variables before building:');
  console.error('   export VITE_API_URL=https://your-backend-url.com/api/v1');
  console.error('   npm run build\n');
  process.exit(1);
}

console.log('✓ All required environment variables are set');
