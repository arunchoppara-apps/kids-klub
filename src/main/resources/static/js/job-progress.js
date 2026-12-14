const progressUrl = document.getElementById('job-progress-url')?.content;
const activeMeta = document.getElementById('job-active');
const active = activeMeta?.content === 'true';

async function poll() {
  if (!progressUrl) return;
  try {
    const res = await fetch(progressUrl, { headers: { Accept: 'application/json' } });
    if (!res.ok) return;
    const body = await res.json();
    const statusEl = document.getElementById('job-status');
    const progressEl = document.getElementById('job-progress');
    const stepEl = document.getElementById('job-current-step');
    if (statusEl) statusEl.textContent = body.status;
    if (progressEl) progressEl.textContent = `${body.progressPercent}%`;
    if (stepEl) stepEl.textContent = body.currentStepType ?? '—';
    const rows = document.querySelectorAll('#job-steps-table tbody tr');
    body.steps?.forEach((s, i) => {
      const cell = rows[i]?.querySelector('.step-status');
      if (cell) cell.textContent = s.status;
    });
    if (!body.active) {
      clearInterval(timer);
    }
  } catch {
    /* ignore transient errors */
  }
}

let timer;
if (progressUrl && active) {
  timer = setInterval(poll, 3000);
  poll();
}