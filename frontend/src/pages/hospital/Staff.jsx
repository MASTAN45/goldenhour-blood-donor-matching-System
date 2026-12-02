import { useState, useEffect } from 'react';
import { User, Phone, Mail, Shield, Plus, Edit2, Trash2, ArrowLeft, Check, X } from 'lucide-react';
import { Link } from 'react-router-dom';
import { hospitals } from '../../lib/api';
import { useToast } from '../../components/Toast';

export const HospitalStaff = () => {
  const showToast = useToast();
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [comingSoon, setComingSoon] = useState(false);
  const [members, setMembers] = useState([]);

  // Modal / Form state for Add or Edit
  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [formData, setFormData] = useState({
    name: '',
    role: '',
    phone: '',
    email: '',
  });
  const [formErrors, setFormErrors] = useState({});

  useEffect(() => {
    loadStaff();
  }, []);

  const loadStaff = async () => {
    try {
      setLoading(true);
      const data = await hospitals.getStaff();
      if (Array.isArray(data)) {
        setMembers(data);
      } else if (data && typeof data === 'object') {
        if (data.staffName) {
          setMembers([{
            id: 1,
            name: data.staffName,
            role: data.staffRole || 'Coordinator',
            phone: data.staffPhone || '',
            email: data.staffEmail || '',
          }]);
        } else {
          setMembers([]);
        }
      } else {
        setMembers([]);
      }
    } catch (err) {
      if (err?.status === 404) {
        setComingSoon(true);
      } else {
        showToast(err?.message || 'Could not load staff contact details', 'error');
      }
    } finally {
      setLoading(false);
    }
  };

  const openAddModal = () => {
    setEditingId(null);
    setFormData({ name: '', role: '', phone: '', email: '' });
    setFormErrors({});
    setModalOpen(true);
  };

  const openEditModal = (member) => {
    setEditingId(member.id);
    setFormData({
      name: member.name || '',
      role: member.role || '',
      phone: member.phone || '',
      email: member.email || '',
    });
    setFormErrors({});
    setModalOpen(true);
  };

  const closeModal = () => {
    setModalOpen(false);
    setEditingId(null);
    setFormData({ name: '', role: '', phone: '', email: '' });
    setFormErrors({});
  };

  const validateForm = () => {
    const errs = {};
    if (!formData.name?.trim()) errs.name = 'Full name is required';
    if (!formData.role?.trim()) errs.role = 'Role or designation is required';
    if (!formData.phone?.trim()) {
      errs.phone = 'Phone number is required';
    } else if (!/^[0-9+\- ]{6,20}$/.test(formData.phone.trim())) {
      errs.phone = 'Invalid phone number format';
    }
    if (formData.email?.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.email.trim())) {
      errs.email = 'Invalid email address format';
    }
    setFormErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!validateForm()) return;

    try {
      setSubmitting(true);
      if (editingId) {
        await hospitals.updateStaffMember(editingId, {
          name: formData.name.trim(),
          role: formData.role.trim(),
          phone: formData.phone.trim(),
          email: formData.email.trim() || null,
        });
        showToast('Contact person details updated', 'success');
      } else {
        await hospitals.addStaff({
          name: formData.name.trim(),
          role: formData.role.trim(),
          phone: formData.phone.trim(),
          email: formData.email.trim() || null,
        });
        showToast('Contact person added', 'success');
      }
      closeModal();
      await loadStaff();
    } catch (err) {
      showToast(err?.message || 'Failed to save contact person', 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async (id, name) => {
    if (!window.confirm(`Remove ${name || 'this contact'} from hospital staff?`)) return;
    try {
      await hospitals.deleteStaffMember(id);
      showToast('Contact person removed', 'success');
      await loadStaff();
    } catch (err) {
      showToast(err?.message || 'Failed to remove contact person', 'error');
    }
  };

  if (loading) {
    return (
      <div className="p-4 md:p-6 max-w-4xl mx-auto space-y-4">
        <div className="skeleton h-10 w-48 rounded-2xl" />
        <div className="glass p-6 rounded-3xl space-y-4">
          {[1, 2, 3].map(i => <div key={i} className="skeleton h-16 rounded-xl" />)}
        </div>
      </div>
    );
  }

  if (comingSoon) {
    return (
      <div className="p-4 md:p-6 max-w-2xl mx-auto space-y-6">
        <div className="glass p-8 rounded-3xl border border-white/10 text-center space-y-3">
          <h2 className="text-xl font-bold text-white">This section is coming soon</h2>
          <p className="text-sm text-white/60">Staff management is being finalized for your hospital account.</p>
          <div className="pt-2">
            <Link to="/hospital/profile" className="btn-secondary inline-block text-sm px-4 py-2 rounded-xl">
              Back to Hospital Profile
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-4xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <Link
            to="/hospital/profile"
            className="p-2 glass rounded-xl text-white/60 hover:text-white transition-colors"
            title="Back to Hospital Profile"
          >
            <ArrowLeft className="w-5 h-5" />
          </Link>
          <div>
            <h1 className="text-3xl font-bold tracking-tight">Staff and Contact Persons</h1>
            <p className="text-sm text-white/60 mt-1">
              Authorized coordinators and emergency dispatch officers ({members.length}/20).
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={openAddModal}
          disabled={members.length >= 20}
          className="btn-primary flex items-center gap-2 text-sm px-4 py-2.5 rounded-xl self-start sm:self-auto disabled:opacity-50"
        >
          <Plus className="w-4 h-4" />
          Add Contact Person
        </button>
      </div>

      {/* Staff List */}
      {members.length === 0 ? (
        <div className="glass p-12 rounded-3xl text-center space-y-4 border border-white/10">
          <User className="w-12 h-12 text-white/30 mx-auto" />
          <div className="space-y-1">
            <p className="text-base font-semibold text-white">No contact persons registered</p>
            <p className="text-xs text-white/60 max-w-md mx-auto">
              Add your primary blood bank coordinator or hospital emergency officer to receive dispatch notifications.
            </p>
          </div>
          <button
            type="button"
            onClick={openAddModal}
            className="btn-secondary text-xs px-4 py-2 rounded-xl inline-flex items-center gap-1.5"
          >
            <Plus className="w-3.5 h-3.5" />
            Add First Contact Person
          </button>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {members.map((member) => (
            <div
              key={member.id}
              className="glass p-5 rounded-3xl border border-white/10 space-y-4 flex flex-col justify-between"
            >
              <div>
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <div className="w-10 h-10 rounded-2xl bg-gold/15 border border-gold/30 flex items-center justify-center text-gold font-bold text-sm">
                      <User className="w-5 h-5" />
                    </div>
                    <div>
                      <h3 className="text-base font-bold text-white">{member.name}</h3>
                      <p className="text-xs text-white/60 flex items-center gap-1 mt-0.5">
                        <Shield className="w-3 h-3 text-gold" />
                        {member.role}
                      </p>
                    </div>
                  </div>

                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() => openEditModal(member)}
                      className="p-2 hover:bg-white/10 rounded-xl text-white/70 hover:text-white transition-colors"
                      title="Edit details"
                    >
                      <Edit2 className="w-4 h-4" />
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDelete(member.id, member.name)}
                      className="p-2 hover:bg-crimson/20 rounded-xl text-crimson/70 hover:text-crimson transition-colors"
                      title="Remove contact"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>

                <div className="mt-4 pt-3 border-t border-white/10 space-y-2 text-xs">
                  <div className="flex items-center gap-2 text-white/80">
                    <Phone className="w-3.5 h-3.5 text-gold flex-shrink-0" />
                    <span>{member.phone || 'No phone provided'}</span>
                  </div>
                  {member.email && (
                    <div className="flex items-center gap-2 text-white/80">
                      <Mail className="w-3.5 h-3.5 text-gold flex-shrink-0" />
                      <span className="truncate">{member.email}</span>
                    </div>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Add / Edit Modal Overlay */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="glass bg-midnight/95 border border-white/20 rounded-3xl p-6 max-w-md w-full space-y-5 shadow-2xl">
            <div className="flex items-center justify-between pb-3 border-b border-white/10">
              <h3 className="text-lg font-bold text-white">
                {editingId ? 'Edit Contact Person' : 'Add New Contact Person'}
              </h3>
              <button
                type="button"
                onClick={closeModal}
                className="p-1.5 hover:bg-white/10 rounded-xl text-white/60 hover:text-white"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label className="text-xs text-white/60 block mb-1">
                  Full Name <span className="text-crimson">*</span>
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Dr. Rajesh Sharma"
                  value={formData.name}
                  onChange={(e) => setFormData({ ...formData, name: e.target.value })}
                  className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
                />
                {formErrors.name && (
                  <p className="text-xs text-crimson mt-1">{formErrors.name}</p>
                )}
              </div>

              <div>
                <label className="text-xs text-white/60 block mb-1">
                  Designation / Role <span className="text-crimson">*</span>
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Blood Bank Coordinator / CMO"
                  value={formData.role}
                  onChange={(e) => setFormData({ ...formData, role: e.target.value })}
                  className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
                />
                {formErrors.role && (
                  <p className="text-xs text-crimson mt-1">{formErrors.role}</p>
                )}
              </div>

              <div>
                <label className="text-xs text-white/60 block mb-1">
                  Direct Phone Number <span className="text-crimson">*</span>
                </label>
                <input
                  type="tel"
                  required
                  placeholder="e.g. +91 9876543210"
                  value={formData.phone}
                  onChange={(e) => setFormData({ ...formData, phone: e.target.value })}
                  className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
                />
                {formErrors.phone && (
                  <p className="text-xs text-crimson mt-1">{formErrors.phone}</p>
                )}
              </div>

              <div>
                <label className="text-xs text-white/60 block mb-1">Official Email Address</label>
                <input
                  type="email"
                  placeholder="e.g. bloodbank@hospital.org"
                  value={formData.email}
                  onChange={(e) => setFormData({ ...formData, email: e.target.value })}
                  className="w-full input-primary px-3.5 py-2.5 text-sm rounded-xl"
                />
                {formErrors.email && (
                  <p className="text-xs text-crimson mt-1">{formErrors.email}</p>
                )}
              </div>

              <div className="pt-3 border-t border-white/10 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={closeModal}
                  className="btn-secondary px-4 py-2 text-xs rounded-xl"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="btn-primary flex items-center gap-1.5 px-5 py-2 text-xs font-semibold rounded-xl"
                >
                  {submitting ? (
                    <span className="animate-spin w-3.5 h-3.5 border-2 border-midnight border-t-transparent rounded-full" />
                  ) : (
                    <Check className="w-3.5 h-3.5" />
                  )}
                  {editingId ? 'Update Contact' : 'Add Contact'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};