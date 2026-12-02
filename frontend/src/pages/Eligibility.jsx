import { Helmet } from 'react-helmet-async';
import { motion } from 'framer-motion';
import { CheckCircle, XCircle, AlertTriangle } from 'lucide-react';
import { AuroraBackground } from '../components/AuroraBackground';
import { EligibilityChecker } from '../components/EligibilityChecker';
import { criteria, temporaryReasons, permanentReasons, beforeTips, afterTips, frequencyNote, disclaimer } from '../content/eligibility';

export const Eligibility = () => {
  return (
    <>
      <Helmet>
        <title>Eligibility Criteria - GoldenHour</title>
        <meta name="description" content="Blood donation eligibility requirements, criteria, temporary and permanent reasons, and eligibility checker" />
      </Helmet>

      <div className="min-h-screen">
        <AuroraBackground />
        <div className="relative z-10 container mx-auto px-4 py-12 max-w-6xl">
          <motion.div initial={{ opacity: 0, y: -20 }} animate={{ opacity: 1, y: 0 }}>
            <h1 className="text-5xl font-bold mb-4">Eligibility Criteria</h1>
            <p className="text-xl text-white/60 mb-8">Who can donate blood and when</p>
          </motion.div>

          <div className="glass p-4 rounded-3xl mb-8 bg-gold/10 border border-gold/30">
            <p className="text-sm text-center">{disclaimer}</p>
          </div>

          <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.1 }}
            className="glass p-8 rounded-3xl mb-8"
          >
            <h2 className="text-3xl font-bold mb-6">Basic Criteria</h2>
            <div className="overflow-x-auto">
              <table className="w-full">
                <thead>
                  <tr className="border-b border-white/10">
                    <th className="text-left py-3 px-4 font-semibold">Criteria</th>
                    <th className="text-left py-3 px-4 font-semibold">Requirement</th>
                    <th className="text-left py-3 px-4 font-semibold">Note</th>
                  </tr>
                </thead>
                <tbody>
                  {criteria.map((c, i) => (
                    <tr key={i} className="border-b border-white/5">
                      <td className="py-3 px-4 font-medium">{c.label}</td>
                      <td className="py-3 px-4 text-white/80">{c.value}</td>
                      <td className="py-3 px-4 text-sm text-white/60">{c.note}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </motion.div>

          <div className="grid md:grid-cols-2 gap-6 mb-8">
            <motion.div initial={{ opacity: 0, x: -20 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: 0.2 }}
              className="glass p-6 rounded-3xl"
            >
              <div className="flex items-center gap-3 mb-4">
                <AlertTriangle className="w-6 h-6 text-gold" />
                <h2 className="text-2xl font-bold">Temporary Reasons to Wait</h2>
              </div>
              <ul className="space-y-2">
                {temporaryReasons.map((reason, i) => (
                  <li key={i} className="flex items-start gap-2">
                    <span className="text-gold mt-1">•</span>
                    <span className="text-white/80 text-sm">{reason}</span>
                  </li>
                ))}
              </ul>
            </motion.div>

            <motion.div initial={{ opacity: 0, x: 20 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: 0.3 }}
              className="glass p-6 rounded-3xl"
            >
              <div className="flex items-center gap-3 mb-4">
                <XCircle className="w-6 h-6 text-crimson" />
                <h2 className="text-2xl font-bold">Permanent Reasons</h2>
              </div>
              <ul className="space-y-2">
                {permanentReasons.map((reason, i) => (
                  <li key={i} className="flex items-start gap-2">
                    <span className="text-crimson mt-1">•</span>
                    <span className="text-white/80 text-sm">{reason}</span>
                  </li>
                ))}
              </ul>
            </motion.div>
          </div>

          <div className="grid md:grid-cols-2 gap-6 mb-8">
            <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.4 }}
              className="glass p-6 rounded-3xl"
            >
              <div className="flex items-center gap-3 mb-4">
                <CheckCircle className="w-6 h-6 text-teal" />
                <h2 className="text-2xl font-bold">Before Donation</h2>
              </div>
              <ul className="space-y-2">
                {beforeTips.map((tip, i) => (
                  <li key={i} className="flex items-start gap-2">
                    <CheckCircle className="w-4 h-4 text-teal mt-0.5 flex-shrink-0" />
                    <span className="text-white/80 text-sm">{tip}</span>
                  </li>
                ))}
              </ul>
            </motion.div>

            <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.5 }}
              className="glass p-6 rounded-3xl"
            >
              <div className="flex items-center gap-3 mb-4">
                <CheckCircle className="w-6 h-6 text-teal" />
                <h2 className="text-2xl font-bold">After Donation</h2>
              </div>
              <ul className="space-y-2">
                {afterTips.map((tip, i) => (
                  <li key={i} className="flex items-start gap-2">
                    <CheckCircle className="w-4 h-4 text-teal mt-0.5 flex-shrink-0" />
                    <span className="text-white/80 text-sm">{tip}</span>
                  </li>
                ))}
              </ul>
            </motion.div>
          </div>

          <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.6 }}
            className="glass p-6 rounded-3xl mb-8"
          >
            <h2 className="text-2xl font-bold mb-3">Donation Frequency</h2>
            <p className="text-white/80">{frequencyNote}</p>
          </motion.div>

          <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.7 }}>
            <EligibilityChecker />
          </motion.div>
        </div>
      </div>
    </>
  );
};