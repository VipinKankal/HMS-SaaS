import { roleApiFetch } from '../../../services/roleApiClient.js';
import { getSessionManager } from '../../../services/sessionManager.js';

const inFlightGets = new Map();

function cloneResponse(response) {
  return typeof response.clone === 'function' ? response.clone() : response;
}

function finishRequest(key, request) {
  request.settled = true;
  if (request.abortTimer !== null) clearTimeout(request.abortTimer);
  if (inFlightGets.get(key) === request) inFlightGets.delete(key);
}

function detachSubscriber(request, signal, onAbort) {
  signal?.removeEventListener('abort', onAbort);
  request.subscribers -= 1;
  if (request.subscribers !== 0 || request.settled || !request.controller) return;
  // Let an immediate StrictMode remount subscribe before aborting the shared GET.
  request.abortTimer = setTimeout(() => {
    request.abortTimer = null;
    if (request.subscribers === 0 && !request.settled) request.controller.abort();
  }, 0);
}

export function doctorPortalGet(path, { signal, ...options } = {}) {
  if (signal?.aborted) {
    return Promise.reject(new DOMException('The request was aborted.', 'AbortError'));
  }

  const manager = getSessionManager('DOCTOR');
  const auth = manager.getAuth();
  const key = JSON.stringify([
    manager.getOwnedSessionId(),
    auth?.user?.id,
    auth?.organizationId,
    auth?.branchId,
    auth?.activeBranchId,
    auth?.user?.organizationId,
    auth?.user?.branchId,
    path,
    options,
  ]);
  let request = inFlightGets.get(key);
  if (!request) {
    const controller = signal ? new AbortController() : null;
    const requestOptions = {
      ...options,
      ...(controller ? { signal: controller.signal } : {}),
    };
    const promise = Object.keys(requestOptions).length
      ? roleApiFetch('DOCTOR', path, requestOptions)
      : roleApiFetch('DOCTOR', path);
    request = { controller, promise, subscribers: 0, abortTimer: null, settled: false };
    inFlightGets.set(key, request);
    promise.then(
      () => finishRequest(key, request),
      () => finishRequest(key, request),
    );
  }

  if (request.abortTimer !== null) {
    clearTimeout(request.abortTimer);
    request.abortTimer = null;
  }
  request.subscribers += 1;

  return new Promise((resolve, reject) => {
    let subscribed = true;
    const detach = () => {
      if (!subscribed) return;
      subscribed = false;
      detachSubscriber(request, signal, onAbort);
    };
    const onAbort = () => {
      detach();
      reject(new DOMException('The request was aborted.', 'AbortError'));
    };

    signal?.addEventListener('abort', onAbort, { once: true });
    request.promise.then(
      (response) => {
        if (!subscribed) return;
        detach();
        resolve(cloneResponse(response));
      },
      (error) => {
        if (!subscribed) return;
        detach();
        reject(error);
      },
    );
  });
}
