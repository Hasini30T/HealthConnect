import { useEffect, useState } from "react";
import { api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import { useAuth } from "../../context/AuthContext.jsx";
import useAsync from "../../hooks/useAsync.js";

export default function Profile() {
  const { user, updateName } = useAuth();
  const { data, loading, error } = useAsync(() => api.getPatient(user.id), [user.id]);
  const [form, setForm] = useState(null);
  const [msg, setMsg] = useState({ type: "", text: "" });
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (data) setForm({ name: data.name, age: data.age, gender: data.gender, phone: data.phone });
  }, [data]);

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    setMsg({ type: "", text: "" });
    setBusy(true);
    try {
      const updated = await api.updatePatient(user.id, { ...form, age: Number(form.age) });
      updateName(updated.name);
      setMsg({ type: "success", text: "Profile updated." });
    } catch (err) {
      setMsg({ type: "error", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <h2>My Profile</h2>
      <Alert>{error}</Alert>
      {loading && <p>Loading…</p>}
      {form && (
        <form className="card form-card" onSubmit={submit}>
          <Alert type={msg.type || "error"}>{msg.text}</Alert>
          <label>Email (cannot be changed)</label>
          <input value={data.email} disabled />
          <label>Full name</label>
          <input name="name" value={form.name} onChange={change} required />
          <div className="row">
            <div>
              <label>Age</label>
              <input name="age" type="number" min="0" max="120" value={form.age} onChange={change} required />
            </div>
            <div>
              <label>Gender</label>
              <select name="gender" value={form.gender} onChange={change}>
                <option>Female</option>
                <option>Male</option>
                <option>Other</option>
              </select>
            </div>
          </div>
          <label>Phone (10 digits)</label>
          <input name="phone" pattern="\d{10}" value={form.phone} onChange={change} required />
          <button className="btn" disabled={busy}>
            {busy ? "Saving…" : "Save changes"}
          </button>
        </form>
      )}
    </>
  );
}
