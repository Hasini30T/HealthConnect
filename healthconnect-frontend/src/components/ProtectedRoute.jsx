import { Navigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext.jsx";
import { homePath } from "../utils.js";

/** Only lets the given role in; everyone else is redirected. */
export default function ProtectedRoute({ role, children }) {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  if (user.role !== role) return <Navigate to={homePath(user.role)} replace />;
  return children;
}
