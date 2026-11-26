import { mountApp } from './ui';
import { initCapabilityPage } from './eval/capability-page';

function setupViewSwitching(): void {
  const btnViewUi = document.getElementById('view-btn-ui');
  const btnViewEval = document.getElementById('view-btn-eval');
  const viewUi = document.getElementById('view-ui-section');
  const viewEval = document.getElementById('view-eval-section');

  if (btnViewUi && btnViewEval && viewUi && viewEval) {
    btnViewUi.onclick = () => {
      btnViewUi.style.background = '#38bdf8';
      btnViewUi.style.color = '#0f172a';
      btnViewEval.style.background = '#334155';
      btnViewEval.style.color = '#f8fafc';
      viewUi.style.display = 'block';
      viewEval.style.display = 'none';
    };

    btnViewEval.onclick = () => {
      btnViewEval.style.background = '#38bdf8';
      btnViewEval.style.color = '#0f172a';
      btnViewUi.style.background = '#334155';
      btnViewUi.style.color = '#f8fafc';
      viewUi.style.display = 'none';
      viewEval.style.display = 'block';
    };
  }
}

document.addEventListener('DOMContentLoaded', () => {
  setupViewSwitching();

  const uiContainer = document.getElementById('app-ui-container');
  if (uiContainer) {
    mountApp(uiContainer);
  }

  initCapabilityPage();
});
