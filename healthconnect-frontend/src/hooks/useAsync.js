import { useCallback, useEffect, useState } from "react";

/** Runs an async function on mount / when deps change. Returns { data, loading, error, reload }. */
export default function useAsync(fn, deps = []) {
  const [state, setState] = useState({ data: null, loading: true, error: "" });

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const load = useCallback(async () => {
    setState((s) => ({ ...s, loading: true, error: "" }));
    try {
      const data = await fn();
      setState({ data, loading: false, error: "" });
    } catch (e) {
      setState({ data: null, loading: false, error: e.message });
    }
  }, deps);

  useEffect(() => {
    load();
  }, [load]);

  return { ...state, reload: load };
}
