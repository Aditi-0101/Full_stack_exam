import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api, ApiError } from '../api/client';

export function JoinInvitePage() {
  const { token } = useParams<{ token: string }>();
  const navigate = useNavigate();
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!token) {
      setError('Missing invitation token');
      return;
    }
    let cancelled = false;
    api.rooms
      .joinByCode({ inviteToken: token })
      .then((room) => {
        if (!cancelled) {
          navigate(`/rooms/${room.id}`, { replace: true });
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setError(err instanceof ApiError ? err.message : 'Unable to redeem invitation');
        }
      });
    return () => {
      cancelled = true;
    };
  }, [token, navigate]);

  return (
    <div className="mx-auto flex min-h-[60vh] max-w-md items-center justify-center px-4">
      <div className="w-full rounded-xl border border-border bg-surface p-6 text-center">
        {error ? (
          <>
            <h1 className="text-lg font-semibold text-rose-300">Invitation Error</h1>
            <p className="mt-2 text-sm text-slate-400">{error}</p>
            <button
              type="button"
              onClick={() => navigate('/dashboard')}
              className="mt-4 rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-black"
            >
              Back to Dashboard
            </button>
          </>
        ) : (
          <p className="text-sm text-slate-300">Joining room via invitation...</p>
        )}
      </div>
    </div>
  );
}
