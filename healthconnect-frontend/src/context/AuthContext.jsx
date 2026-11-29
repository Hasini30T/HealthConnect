import { createContext, useContext, useEffect, useState } from "react";
import { api, clearUser, getStoredUser, storeUser } from "../api/client.js";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(getStoredUser()); // { token, id, name, role }

  // The API layer fires this event when the backend answers 401 (expired / invalid token)
  useEffect(() => {
    const onUnauthorized = () => setUser(null);
    window.addEventListener("hc-unauthorized", onUnauthorized);
    return () => window.removeEventListener("hc-unauthorized", onUnauthorized);
  }, []);

  async function login(role, credentials) {
    const data =
      role === "DOCTOR" ? await api.loginDoctor(credentials) : await api.loginPatient(credentials);
    storeUser(data);
    setUser(data);
    return data;
  }

  function logout() {
    clearUser();
    setUser(null);
  }

  function updateName(name) {
    const updated = { ...user, name };
    storeUser(updated);
    setUser(updated);
  }

  return (
    <AuthContext.Provider value={{ user, login, logout, updateName }}>{children}</AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
