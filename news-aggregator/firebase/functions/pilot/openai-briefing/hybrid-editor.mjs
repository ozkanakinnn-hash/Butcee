// Unwired pilot: no network, credentials, scheduler or publisher in this module.
// The paid gateway must atomically reserve shared budget and claim jobKey before calling OpenAI.
export const ROLES = Object.freeze(['akis', 'bulten', 'x', 'ozet']);
export const AKIS_SLOTS = Object.freeze(['sabah', 'ogle', 'aksam', 'gece', 'haftasonu']);
export const DEFAULT_POLICY = Object.freeze({ mode: 'off' });
const allowedModes = ['off', 'shadow', 'enforce'];
const hold = (reason) => ({ status: 'hold', source: null, value: null, reason });
const safe = (source, value, reason, shadow = null) => ({ status: 'ready', source, value, reason, shadow });

// All callbacks are injected by the owning service. validate must check actual source data,
// the existing safety rules, role contract and content length. An LLM verdict is not evidence.
export async function runHybridEditor({ role, jobKey, policy = DEFAULT_POLICY,
  enabled = true, sources, free, validate, paidOnce }) {
  if (!ROLES.includes(role) || typeof jobKey !== 'string' || !jobKey.trim() ||
      !allowedModes.includes(policy.mode) || typeof free !== 'function' ||
      typeof validate !== 'function') throw new TypeError('invalid job configuration');
  if (!enabled) return hold('role_disabled');
  if (!Array.isArray(sources) || !sources.length) return hold('no_sources');
  const valid = async (value) => {
    if (value == null || (typeof value === 'string' && !value.trim())) return false;
    try { return (await validate(value, sources, role)) === true; } catch { return false; }
  };
  let original = null;
  try { original = await free(); } catch { /* fallback eligible */ }
  const originalValid = await valid(original);
  const unchanged = (reason) => originalValid ? safe('free', original, reason) : hold(reason);
  if (policy.mode === 'off') return unchanged('paid_disabled');
  if (typeof paidOnce !== 'function') return unchanged('gateway_unavailable');
  let response;
  try {
    // Stable key across retries/modes; gateway owns atomic lock, budget, caching and unknown outcomes.
    response = await paidOnce({ role, jobKey, purpose: originalValid ? 'review' : 'fallback',
      sources, draft: originalValid ? original : null });
  } catch { return unchanged('gateway_error'); }
  if (!response || response.status !== 'ok') return unchanged('paid_unavailable');
  const { decision, value } = response;
  let candidate;
  if (decision === 'accept' && originalValid) candidate = safe('free', original, 'review_pass');
  else if (decision === 'revise' && await valid(value)) candidate = safe('openai', value, originalValid ? 'review_revised' : 'fallback_generated');
  else if (decision === 'reject') candidate = hold('editor_rejected');
  else candidate = hold('invalid_editor_result');
  // Shadow results never affect existing production output. Enforce never publishes a known rejected/invalid draft.
  if (policy.mode === 'shadow') {
    return { ...unchanged('shadow_only'), shadow: candidate };
  }
  return candidate;
}
