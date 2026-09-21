import { useEffect, useRef, useState } from 'react';
import { Button } from '@/components/ui/button';
import { Loader2 } from 'lucide-react';

const GOOGLE_IDENTITY_SCRIPT = 'https://accounts.google.com/gsi/client';
let googleScriptPromise;

const loadGoogleIdentityServices = () => {
  if (typeof window === 'undefined') {
    return Promise.reject(new Error('Google Sign-In is only available in a browser'));
  }

  if (window.google?.accounts?.id) {
    return Promise.resolve(window.google);
  }

  if (googleScriptPromise) {
    return googleScriptPromise;
  }

  googleScriptPromise = new Promise((resolve, reject) => {
    const existingScript = document.querySelector('script[data-google-identity-services]');
    if (existingScript) {
      existingScript.addEventListener('load', () => resolve(window.google), { once: true });
      existingScript.addEventListener('error', () => reject(new Error('Google Sign-In script failed to load')), { once: true });
      return;
    }

    const script = document.createElement('script');
    script.src = GOOGLE_IDENTITY_SCRIPT;
    script.async = true;
    script.defer = true;
    script.dataset.googleIdentityServices = 'true';
    script.onload = () => resolve(window.google);
    script.onerror = () => reject(new Error('Google Sign-In script failed to load'));
    document.head.appendChild(script);
  });

  return googleScriptPromise;
};

const GoogleLoginButton = ({
  clientId,
  disabled = false,
  onCredential,
  onError,
  unavailableLabel = 'Google Sign-In unavailable',
  loadingLabel = 'Loading Google Sign-In',
}) => {
  const buttonRef = useRef(null);
  const disabledRef = useRef(disabled);
  const onCredentialRef = useRef(onCredential);
  const onErrorRef = useRef(onError);
  const [status, setStatus] = useState(clientId ? 'loading' : 'unavailable');

  useEffect(() => {
    disabledRef.current = disabled;
    onCredentialRef.current = onCredential;
    onErrorRef.current = onError;
  }, [disabled, onCredential, onError]);

  useEffect(() => {
    let active = true;
    const renderedButton = buttonRef.current;

    if (!clientId) {
      setStatus('unavailable');
      return () => {
        active = false;
      };
    }

    setStatus('loading');
    loadGoogleIdentityServices()
      .then((google) => {
        if (!active || !renderedButton || !google?.accounts?.id) {
          return;
        }

        renderedButton.replaceChildren();
        google.accounts.id.initialize({
          client_id: clientId,
          callback: (response) => {
            if (disabledRef.current) {
              return;
            }
            if (!response?.credential) {
              onErrorRef.current?.(new Error('Google did not return a credential'));
              return;
            }
            onCredentialRef.current?.(response.credential);
          },
        });
        google.accounts.id.renderButton(renderedButton, {
          theme: 'outline',
          size: 'large',
          width: 220,
          text: 'signin_with',
        });
        setStatus('ready');
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setStatus('unavailable');
        onErrorRef.current?.(error);
      });

    return () => {
      active = false;
      if (renderedButton) {
        renderedButton.replaceChildren();
      }
    };
  }, [clientId]);

  if (status === 'unavailable') {
    return (
      <Button type="button" variant="outline" disabled className="w-full border-white/20 text-white/50">
        {unavailableLabel}
      </Button>
    );
  }

  return (
    <div
      ref={buttonRef}
      aria-busy={status === 'loading'}
      className={`flex min-h-10 items-center justify-center overflow-hidden ${disabled ? 'pointer-events-none opacity-60' : ''}`}
    >
      {status === 'loading' && <Loader2 className="h-5 w-5 animate-spin text-white" aria-label={loadingLabel} />}
    </div>
  );
};

export default GoogleLoginButton;
