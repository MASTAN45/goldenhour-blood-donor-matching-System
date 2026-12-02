import { useState, useRef } from 'react';
import { Upload, Download, FileText, CheckCircle, AlertCircle, AlertTriangle, X, ArrowLeft } from 'lucide-react';
import { Link } from 'react-router-dom';
import { motion, AnimatePresence } from 'framer-motion';
import { admin } from '../../lib/api';
import { useToast } from '../../components/Toast';
import { getStepSlideVariants, SuccessMoment, useReducedMotionSafe } from '../../motion';

const STEPS = ['Select Target', 'Upload CSV', 'Preview & Validate', 'Options', 'Confirm'];

export const AdminCsvImport = () => {
  const toast = useToast();
  const fileRef = useRef(null);
  const reduced = useReducedMotionSafe();
  const stageVariants = getStepSlideVariants(1, reduced);

  const [step, setStep] = useState(0);
  const [targetType, setTargetType] = useState('');
  const [file, setFile] = useState(null);
  const [csvContent, setCsvContent] = useState('');
  const [preview, setPreview] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [options, setOptions] = useState({ skipErrors: true, skipDuplicates: true });
  const [result, setResult] = useState(null);

  const handleDownloadTemplate = async () => {
    try {
      const url = `${import.meta.env.VITE_API_URL || '/api/v1'}/admin/import/${targetType}/template`;
      const token = localStorage.getItem('accessToken');
      const res = await fetch(url, {
        headers: token ? { Authorization: `Bearer ${token}` } : {}
      });
      if (!res.ok) throw new Error('Failed to download template');
      const blob = await res.blob();
      const a = document.createElement('a');
      a.href = URL.createObjectURL(blob);
      a.download = `${targetType}-import-template.csv`;
      document.body.appendChild(a);
      a.click();
      URL.revokeObjectURL(a.href);
      a.remove();
      toast('Template downloaded', 'success');
    } catch (err) {
      toast('Failed to download template', 'error');
    }
  };

  const handleFileSelect = (e) => {
    const selected = e.target.files[0];
    if (!selected) return;
    setError(null);

    if (!selected.name.endsWith('.csv')) {
      setError('Please select a .csv file');
      return;
    }
    if (selected.size > 2 * 1024 * 1024) {
      setError('File exceeds 2 MB limit');
      return;
    }

    setFile(selected);
    const reader = new FileReader();
    reader.onload = (ev) => {
      setCsvContent(ev.target.result);
    };
    reader.readAsText(selected, 'UTF-8');
  };

  const handlePreview = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await admin.previewImport(targetType, csvContent);
      setPreview(res);
      setStep(2);
    } catch (err) {
      setError(err.message || 'Failed to preview CSV');
    } finally {
      setLoading(false);
    }
  };

  const handleCommit = async () => {
    if (!preview?.jobId) return;
    setLoading(true);
    setError(null);
    try {
      const res = await admin.commitImport(preview.jobId, options);
      setResult(res);
      setStep(4);
      toast(`Import complete: ${res.created} records created`, 'success');
    } catch (err) {
      setError(err.message || 'Import failed');
    } finally {
      setLoading(false);
    }
  };

  const handleCancel = async () => {
    if (preview?.jobId) {
      try { await admin.cancelImport(preview.jobId); } catch {}
    }
    setStep(0);
    setTargetType('');
    setFile(null);
    setCsvContent('');
    setPreview(null);
    setResult(null);
    setError(null);
  };

  const statusIcon = (status) => {
    if (status === 'VALID') return <CheckCircle className="w-4 h-4 text-green-500" />;
    if (status === 'WARNING') return <AlertTriangle className="w-4 h-4 text-yellow-500" />;
    return <AlertCircle className="w-4 h-4 text-crimson" />;
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <Link to="/admin" className="text-white/60 hover:text-white">
            <ArrowLeft className="w-5 h-5" />
          </Link>
          <h1 className="text-2xl font-bold">CSV Import</h1>
        </div>
      </div>

      {/* Progress steps */}
      <div className="flex items-center gap-2">
        {STEPS.map((s, i) => (
          <div key={s} className="flex items-center gap-2">
            <div className={`w-8 h-8 rounded-full flex items-center justify-center text-xs font-bold ${
              i < step ? 'bg-green-500/20 text-green-400' :
              i === step ? 'bg-gold/20 text-gold' : 'bg-white/5 text-white/30'
            }`}>
              {i < step ? <CheckCircle className="w-4 h-4" /> : i + 1}
            </div>
            <span className={`text-xs hidden sm:block ${
              i <= step ? 'text-white/80' : 'text-white/30'
            }`}>{s}</span>
            {i < STEPS.length - 1 && <div className="w-4 h-px bg-white/10" />}
          </div>
        ))}
      </div>

      {error && (
        <div className="p-4 rounded-2xl bg-crimson/10 border border-crimson/30 flex items-start gap-3">
          <AlertCircle className="w-5 h-5 text-crimson flex-shrink-0 mt-0.5" />
          <p className="text-sm text-crimson">{error}</p>
          <button onClick={() => setError(null)} className="ml-auto"><X className="w-4 h-4 text-crimson" /></button>
        </div>
      )}

      {/* Stage transitions (pose-to-pose) */}
      <AnimatePresence mode="wait">
      {/* Step 0: Select Target */}
      {step === 0 && (
        <motion.div key="csv-step-0" initial={stageVariants.initial} animate={stageVariants.animate} exit={stageVariants.exit} className="glass p-6 rounded-2xl space-y-4">
          <h3 className="text-lg font-semibold">Select Import Target</h3>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {['hospitals', 'donors'].map((t) => (
              <button
                key={t}
                onClick={() => { setTargetType(t); setStep(1); }}
                className={`p-6 rounded-xl border-2 transition-colors text-left ${
                  targetType === t
                    ? 'border-gold bg-gold/10'
                    : 'border-white/10 hover:border-white/30 bg-white/5'
                }`}
              >
                <FileText className="w-8 h-8 mb-2 text-gold" />
                <h4 className="font-semibold capitalize">{t}</h4>
                <p className="text-sm text-white/60 mt-1">
                  Import {t} from a CSV file
                </p>
              </button>
            ))}
          </div>
        </motion.div>
      )}

      {/* Step 1: Upload */}
      {step === 1 && (
        <motion.div key="csv-step-1" initial={stageVariants.initial} animate={stageVariants.animate} exit={stageVariants.exit} className="glass p-6 rounded-2xl space-y-4">
          <div className="flex items-center justify-between">
            <h3 className="text-lg font-semibold">Upload CSV File</h3>
            <button onClick={handleDownloadTemplate} className="text-sm text-gold hover:text-gold/80 flex items-center gap-1">
              <Download className="w-4 h-4" /> Download Template
            </button>
          </div>

          <div
            onClick={() => fileRef.current?.click()}
            className="border-2 border-dashed border-white/20 rounded-xl p-12 text-center cursor-pointer hover:border-gold/50 transition-colors"
          >
            <Upload className="w-12 h-12 mx-auto mb-3 text-white/40" />
            {file ? (
              <div>
                <p className="font-medium">{file.name}</p>
                <p className="text-sm text-white/60">{(file.size / 1024).toFixed(1)} KB</p>
              </div>
            ) : (
              <div>
                <p className="text-white/60">Click to select a CSV file</p>
                <p className="text-xs text-white/40 mt-1">Max 2 MB, .csv only, UTF-8 encoding</p>
              </div>
            )}
          </div>
          <input
            ref={fileRef}
            type="file"
            accept=".csv"
            onChange={handleFileSelect}
            className="hidden"
          />

          <div className="flex gap-3 justify-end">
            <button onClick={handleCancel} className="px-4 py-2 text-white/60 hover:text-white">
              Cancel
            </button>
            <button
              onClick={handlePreview}
              disabled={!file || loading}
              className="btn-primary"
            >
              {loading ? 'Validating...' : 'Preview & Validate'}
            </button>
          </div>
        </motion.div>
      )}

      {/* Step 2: Preview */}
      {step === 2 && preview && (
        <motion.div key="csv-step-2" initial={stageVariants.initial} animate={stageVariants.animate} exit={stageVariants.exit} className="glass p-6 rounded-2xl space-y-4">
          <h3 className="text-lg font-semibold">Preview Results</h3>

          <div className="grid grid-cols-3 gap-4">
            <div className="p-4 rounded-xl bg-green-500/10 text-center">
              <p className="text-2xl font-bold text-green-400">{preview.validRows}</p>
              <p className="text-xs text-green-400/80">Valid</p>
            </div>
            <div className="p-4 rounded-xl bg-yellow-500/10 text-center">
              <p className="text-2xl font-bold text-yellow-400">{preview.warningRows}</p>
              <p className="text-xs text-yellow-400/80">Warnings</p>
            </div>
            <div className="p-4 rounded-xl bg-crimson/10 text-center">
              <p className="text-2xl font-bold text-crimson">{preview.errorRows}</p>
              <p className="text-xs text-crimson/80">Errors</p>
            </div>
          </div>

          <div className="max-h-96 overflow-y-auto space-y-2">
            {(preview.rows || []).map((row) => (
              <div key={row.row} className={`p-3 rounded-lg flex items-start gap-3 ${
                row.status === 'VALID' ? 'bg-green-500/5' :
                row.status === 'WARNING' ? 'bg-yellow-500/5' : 'bg-crimson/5'
              }`}>
                {statusIcon(row.status)}
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-medium">Row {row.row}</p>
                  <p className="text-xs text-white/60 truncate">
                    {Object.values(row.data || {}).slice(0, 3).join(', ')}
                  </p>
                  {row.messages?.length > 0 && (
                    <p className="text-xs mt-1 text-yellow-400">{row.messages.join('; ')}</p>
                  )}
                </div>
              </div>
            ))}
          </div>

          <div className="flex gap-3 justify-end">
            <button onClick={handleCancel} className="px-4 py-2 text-white/60 hover:text-white">
              Cancel
            </button>
            <button onClick={() => setStep(3)} className="btn-primary">
              Configure Options
            </button>
          </div>
        </motion.div>
      )}

      {/* Step 3: Options */}
      {step === 3 && (
        <motion.div key="csv-step-3" initial={stageVariants.initial} animate={stageVariants.animate} exit={stageVariants.exit} className="glass p-6 rounded-2xl space-y-4">
          <h3 className="text-lg font-semibold">Import Options</h3>

          <label className="flex items-center gap-3 p-4 rounded-xl bg-white/5">
            <input
              type="checkbox"
              checked={options.skipErrors}
              onChange={(e) => setOptions({ ...options, skipErrors: e.target.checked })}
              className="w-5 h-5 accent-gold"
            />
            <div>
              <p className="font-medium">Skip error rows</p>
              <p className="text-xs text-white/60">Rows with errors will be skipped instead of blocking the import</p>
            </div>
          </label>

          <label className="flex items-center gap-3 p-4 rounded-xl bg-white/5">
            <input
              type="checkbox"
              checked={options.skipDuplicates}
              onChange={(e) => setOptions({ ...options, skipDuplicates: e.target.checked })}
              className="w-5 h-5 accent-gold"
            />
            <div>
              <p className="font-medium">Skip duplicates</p>
              <p className="text-xs text-white/60">Rows with existing emails or registration numbers will be skipped</p>
            </div>
          </label>

          <div className="flex gap-3 justify-end">
            <button onClick={() => setStep(2)} className="px-4 py-2 text-white/60 hover:text-white">
              Back
            </button>
            <button onClick={handleCommit} disabled={loading} className="btn-primary">
              {loading ? 'Importing...' : `Import ${preview?.validRows || 0} Records`}
            </button>
          </div>
        </motion.div>
      )}

      {/* Step 4: Result */}
      {step === 4 && result && (
        <motion.div key="csv-step-4" initial={stageVariants.initial} animate={stageVariants.animate} exit={stageVariants.exit} className="glass p-6 rounded-2xl space-y-4 text-center">
          <SuccessMoment title="Import Complete" />
          <div className="grid grid-cols-2 gap-4 max-w-xs mx-auto">
            <div className="p-4 rounded-xl bg-green-500/10">
              <p className="text-2xl font-bold text-green-400">{result.created}</p>
              <p className="text-xs text-green-400/80">Created</p>
            </div>
            <div className="p-4 rounded-xl bg-white/5">
              <p className="text-2xl font-bold text-white/60">{result.skipped}</p>
              <p className="text-xs text-white/40">Skipped</p>
            </div>
          </div>
          {result.errors?.length > 0 && (
            <div className="text-left p-4 rounded-xl bg-crimson/5">
              <p className="text-sm font-medium text-crimson mb-2">Errors:</p>
              {result.errors.map((e, i) => (
                <p key={i} className="text-xs text-crimson/80">{e}</p>
              ))}
            </div>
          )}
          <button onClick={handleCancel} className="btn-primary">
            Start New Import
          </button>
        </motion.div>
      )}
      </AnimatePresence>
    </div>
  );
};
