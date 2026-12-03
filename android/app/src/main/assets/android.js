// Ponte do Despertador HPS com IA para o app Android.
// Carregado depois do script principal: troca os recursos de navegador (notificações web,
// vibração, voz, tela acesa) pelos recursos nativos do Android (window.DespAndroid).
// Made by Evangelista P. Silva
(function () {
  const A = window.DespAndroid;
  if (!A) return;
  document.documentElement.classList.add('android');

  // --- alarmes nativos (tocam mesmo com o app fechado e a tela bloqueada) ---
  let agendarTimer = null;
  window.scheduleOSNotifs = function () {
    clearTimeout(agendarTimer);
    agendarTimer = setTimeout(() => {
      try {
        A.agendar(JSON.stringify({
          schedules: st.schedules.map(s => ({ id: s.id, name: s.name, time: s.time, enabled: !!s.enabled })),
          days: st.days,
          som: st.som === 'som',
          snooze: st.snooze ? { id: st.snooze.id, name: st.snooze.name, time: st.snooze.scheduledTime, ts: st.snooze.ts } : null
        }));
      } catch (e) {}
    }, 150);
  };
  // As notificações agora são do sistema; quando a página pede uma notificação com horário
  // (soneca), só reagenda os alarmes nativos.
  window.notify = function (title, body, ts) { if (ts) scheduleOSNotifs(); };

  const registrarOriginal = window.recordPunch;
  window.recordPunch = function () { const r = registrarOriginal.apply(this, arguments); scheduleOSNotifs(); return r; };

  // --- modo tela bloqueada: pede as permissões do Android ---
  window.enableKeepAlive = function () { st.keepAlive = true; };
  window.activateLockMode = function () { st.keepAlive = true; A.ativarAlarmes(); };
  window.lockUI = function () {
    let ok = false;
    try { ok = A.alarmesProntos(); } catch (e) {}
    const dot = document.getElementById('lock-dot'), txt = document.getElementById('lock-text');
    if (ok) { dot.className = 'w-2 h-2 rounded-full bg-emerald-700 animate-pulse'; txt.textContent = 'Alarmes: ATIVOS'; }
    else { dot.className = 'w-2 h-2 rounded-full bg-slate-950'; txt.textContent = 'Ativar Alarmes'; }
  };
  window.__despStatus = function () { lockUI(); scheduleOSNotifs(); };

  // --- tela acesa ---
  window.reqWakeLock = async function () { A.telaAcesa(true); st.wl = {}; st.wlWanted = true; wlUI(true); return true; };
  window.toggleWakeLock = async function () {
    if (st.wl) { A.telaAcesa(false); st.wl = null; st.wlWanted = false; wlUI(false); toast('Tela Acesa desativada.', 'info'); }
    else { await reqWakeLock(); toast('Tela mantida acesa com o app aberto.', 'success'); }
  };

  // --- vibração ---
  window.startVib = function () { A.vibrar(true); };
  window.stopVib = function () { A.vibrar(false); };

  // --- som do alarme (toque de alarme do Android, em volume de alarme) ---
  window.startSom = function () { if (st.som === 'som') A.som(true); };
  window.stopSom = function () { A.som(false); };

  // --- voz ---
  window.speak = function (text) { try { A.falar(String(text).replace(/[📊🏦⏱️🟠🔴🟢📋⚡✅•🎨🧹🕐]/gu, '')); } catch (e) {} };
  window.initVoice = function () {};
  window.startVoice = function () { document.getElementById('btn-mic').classList.add('a-bg'); A.ouvir(); };
  window.__despVoz = function (t) {
    document.getElementById('btn-mic').classList.remove('a-bg');
    if (!t) return;
    document.getElementById('chat-input').value = t;
    addMsg(t, 'me'); handleCommand(t);
  };

  // --- alarme disparado pelo sistema ---
  window.__despAlarme = function (o) {
    if (!o || st.activeAlert) return;
    if (o.snooze) st.snooze = null;
    else {
      const k = `${dateKey()}_${o.id}_${o.time}`;
      if (st.triggered[k]) return;
      st.triggered[k] = true; saveTrig();
    }
    fireAlert({ id: o.id, name: o.name, time: o.time }, false);
  };

  // --- exportar .ics: no app o alarme já é nativo ---
  window.exportICS = function () { toast('No app os alarmes já tocam pelo próprio Android.', 'info'); };

  window.addEventListener('DOMContentLoaded', () => {
    const ics = document.getElementById('btn-ics');
    if (ics) ics.style.display = 'none';
    setTimeout(() => { scheduleOSNotifs(); lockUI(); try { A.paginaPronta(); } catch (e) {} }, 300);
  });
})();
