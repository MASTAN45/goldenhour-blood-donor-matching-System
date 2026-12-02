import { motion } from 'framer-motion';
import { Building2 } from 'lucide-react';

export const AwaitingVerification = ({ onGoToLogin }) => {
  return (
    <motion.div 
      initial={{ opacity: 0, scale: 0.9 }} 
      animate={{ opacity: 1, scale: 1 }} 
      className="glass p-12 rounded-4xl max-w-2xl text-center"
    >
      <div className="w-16 h-16 bg-gold/20 rounded-full flex items-center justify-center mx-auto mb-6">
        <Building2 className="w-8 h-8 text-gold" />
      </div>
      <h1 className="text-3xl font-bold mb-4">Awaiting Verification</h1>
      <p className="text-lg text-white/80 mb-6">
        Your hospital registration is under review. An admin will verify your details and 
        approve your account soon.
      </p>
      <p className="text-white/60 mb-8">
        You'll receive an email once your account is verified. This usually takes 24-48 hours.
      </p>
      <button onClick={onGoToLogin} className="btn-primary">
        Go to Login
      </button>
    </motion.div>
  );
};