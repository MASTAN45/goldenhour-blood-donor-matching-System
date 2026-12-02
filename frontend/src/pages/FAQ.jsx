import { useState, useEffect, useMemo } from 'react';
import { Helmet } from 'react-helmet-async';
import { motion } from 'framer-motion';
import { Search, ChevronDown, ChevronUp, MessageCircle, Heart } from 'lucide-react';
import { AuroraBackground } from '../components/AuroraBackground';
import { chat } from '../lib/api';
import { faqs as fallbackFaqs } from '../content/faq';
import { DURATIONS, EASINGS, getListItemVariants, useReducedMotionSafe } from '../motion';

const CATEGORY_LABELS = {
  about: 'About',
  donation: 'Donation',
  eligibility: 'Eligibility',
  health: 'Health',
  app: 'Using GoldenHour',
  hospital: 'For Hospitals',
  admin: 'Admin',
};

function formatCategory(cat) {
  if (!cat) return 'General';
  const key = String(cat).trim().toLowerCase();
  return CATEGORY_LABELS[key] || (cat.charAt(0).toUpperCase() + cat.slice(1));
}

export const FAQ = () => {
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('All');
  const [openId, setOpenId] = useState(null);
  const [faqItems, setFaqItems] = useState(fallbackFaqs);
  const reduced = useReducedMotionSafe();

  useEffect(() => {
    let active = true;
    chat.getFaq()
      .then((entries) => {
        if (active && Array.isArray(entries) && entries.length > 0) {
          setFaqItems(entries.map((entry) => ({
            ...entry,
            category: formatCategory(entry.category),
          })));
        }
      })
      .catch(() => {
        // Keep bundled fallback FAQs aligned with backend chat/faq.json
      });
    return () => { active = false; };
  }, []);

  const categories = useMemo(() => {
    const seen = new Set(['All']);
    faqItems.forEach((f) => seen.add(f.category || 'General'));
    return [...seen];
  }, [faqItems]);

  const filteredFaqs = faqItems.filter(faq => {
    const matchesCategory = category === 'All' || faq.category === category;
    const matchesSearch = !search || 
      faq.question.toLowerCase().includes(search.toLowerCase()) ||
      faq.answer.toLowerCase().includes(search.toLowerCase());
    return matchesCategory && matchesSearch;
  });

  const jsonLd = {
    '@context': 'https://schema.org',
    '@type': 'FAQPage',
    mainEntity: faqItems.map(faq => ({
      '@type': 'Question',
      name: faq.question,
      acceptedAnswer: {
        '@type': 'Answer',
        text: faq.answer
      }
    }))
  };

  return (
    <>
      <Helmet>
        <title>Frequently Asked Questions - GoldenHour</title>
        <meta name="description" content="Common questions about blood donation eligibility, frequency, health requirements, and using GoldenHour" />
        <script type="application/ld+json">{JSON.stringify(jsonLd)}</script>
      </Helmet>

      <div className="min-h-screen">
        <AuroraBackground />
        <div className="relative z-10 container mx-auto px-4 py-12 max-w-4xl">
          <motion.div initial={{ opacity: 0, y: -20 }} animate={{ opacity: 1, y: 0 }}>
            <h1 className="text-5xl font-bold mb-4">Frequently Asked Questions</h1>
            <p className="text-xl text-white/60 mb-8">Everything you need to know about blood donation</p>
          </motion.div>

          {/* Jaanu Card */}
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.05 }}
            className="glass rounded-3xl p-6 mb-6 border border-crimson/20 bg-gradient-to-r from-crimson/5 to-transparent"
          >
            <div className="flex items-center gap-4">
              <div className="w-12 h-12 rounded-full bg-gradient-to-br from-crimson to-rose-700 flex items-center justify-center flex-shrink-0">
                <span className="text-white font-bold text-lg font-serif">J</span>
              </div>
              <div className="flex-1">
                <h2 className="text-lg font-semibold text-white flex items-center gap-2">
                  Meet Jaanu <Heart className="w-4 h-4 text-crimson fill-crimson" />
                </h2>
                <p className="text-sm text-white/60 mt-0.5">
                  The heart of GoldenHour. Any doubts? Ask Jaanu — press the <span className="text-crimson font-medium">J</span> button at the bottom right, or press <kbd className="px-1.5 py-0.5 rounded bg-white/10 text-white/70 text-xs">?</kbd> on your keyboard.
                </p>
              </div>
            </div>
          </motion.div>

          <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.1 }}
            className="glass p-6 rounded-3xl mb-6"
          >
            <div className="relative">
              <Search className="absolute left-4 top-1/2 -translate-y-1/2 w-5 h-5 text-white/60" />
              <input
                type="search"
                placeholder="Search questions..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full glass pl-12 pr-4 py-3 rounded-2xl"
                aria-label="Search FAQs"
              />
            </div>
          </motion.div>

          <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ delay: 0.2 }}
            className="flex gap-2 mb-8 flex-wrap"
          >
            {categories.map(cat => (
              <button
                key={cat}
                onClick={() => setCategory(cat)}
                className={`px-4 py-2 rounded-2xl transition-all ${
                  category === cat ? 'bg-gold text-midnight font-semibold' : 'glass hover:bg-white/10'
                }`}
              >
                {cat}
              </button>
            ))}
          </motion.div>

          <div className="space-y-4">
            {filteredFaqs.length === 0 ? (
              <div className="glass p-12 rounded-3xl text-center">
                <p className="text-white/60">No questions match your search</p>
              </div>
            ) : (
              filteredFaqs.map((faq, index) => {
                const vars = getListItemVariants(index, reduced);
                return (
                <motion.div
                  key={faq.id}
                  initial={vars.initial}
                  animate={vars.animate}
                  className="glass rounded-3xl overflow-hidden"
                >
                  <button
                    onClick={() => setOpenId(openId === faq.id ? null : faq.id)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        setOpenId(openId === faq.id ? null : faq.id);
                      }
                    }}
                    className="w-full p-6 text-left flex items-start justify-between hover:bg-white/5 transition-colors"
                    aria-expanded={openId === faq.id}
                    aria-controls={`answer-${faq.id}`}
                  >
                    <div className="flex-1 pr-4">
                      <span className="text-xs text-gold font-semibold mb-2 block">{faq.category}</span>
                      <h3 className="text-lg font-semibold">{faq.question}</h3>
                    </div>
                    {openId === faq.id ? (
                      <ChevronUp className="w-6 h-6 text-gold flex-shrink-0" />
                    ) : (
                      <ChevronDown className="w-6 h-6 text-white/60 flex-shrink-0" />
                    )}
                  </button>
                  {openId === faq.id && (
                    <motion.div
                      initial={{ opacity: 0, y: reduced ? 0 : -4 }}
                      animate={{ opacity: 1, y: 0 }}
                      transition={{ duration: reduced ? DURATIONS.reduced : DURATIONS.fast, ease: EASINGS.standard }}
                      id={`answer-${faq.id}`}
                      className="px-6 pb-6 text-white/80"
                      role="region"
                    >
                      {faq.answer}
                    </motion.div>
                  )}
                </motion.div>
                );
              })
            )}
          </div>

          <div className="mt-12 glass p-6 rounded-3xl text-center space-y-3">
            <div className="flex items-center justify-center gap-2">
              <MessageCircle className="w-5 h-5 text-crimson" />
              <p className="text-sm font-medium text-white">Can&apos;t find your answer?</p>
            </div>
            <p className="text-sm text-white/60">
              Ask Jaanu using the chat button, or contact your local blood bank or the medical officer.
            </p>
            
          </div>
        </div>
      </div>
    </>
  );
};