import { useEffect, useState } from 'react';

// The caller memoizes load; ignore responses belonging to a previous route/request.
export function useApiResource(load) {
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState({ load: null, revision: -1, data: null, error: '' });
  useEffect(() => {
    let active = true;
    load().then(data => {
      if (active) setState({ load, revision, data, error: '' });
    }).catch(error => {
      if (active) setState({ load, revision, data: null, error: error.message || 'Không tải được dữ liệu' });
    });
    return () => { active = false; };
  }, [load, revision]);
  const loading = state.load !== load || state.revision !== revision;
  return {
    data: loading ? null : state.data,
    error: loading ? '' : state.error,
    loading,
    reload: () => setRevision(value => value + 1),
  };
}
