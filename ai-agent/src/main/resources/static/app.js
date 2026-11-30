'use strict';

// API keys and the Gemini HTTP client stay on the Java server.
const byId = (id) => document.getElementById(id);
const ui = {
  provider: byId('provider'), model: byId('model'), verifiedAt: byId('verification-time'),
  notice: byId('notice'), setup: byId('setup'), refresh: byId('refresh-button'),
  error: byId('global-error'), history: byId('chat-history'), status: byId('chat-status'),
  form: byId('chat-form'), message: byId('message'), send: byId('send-button'),
  reset: byId('reset-button'), retry: byId('retry-box'), retryMessage: byId('retry-message'),
  retryButton: byId('retry-button'), voice: byId('voice-button'),
  voiceConsent: byId('voice-consent'), inputKind: byId('input-kind'), count: byId('character-count'),
};
const exampleButtons = [...document.querySelectorAll('[data-example]')];
const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
let config = null;
let loading = true;
let sending = false;
let resetting = false;
let failed = null;
let inputKind = 'TEXT';
let recognition = null;
let voiceGeneration = 0;

function element(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = String(text);
  return node;
}
function errorText(error) {
  return typeof error?.message === 'string'
    ? error.message.slice(0, 500)
    : '요청을 처리하지 못했어요. 잠시 뒤 다시 시도해 주세요.';
}
function showError(message) { ui.error.textContent = message; ui.error.hidden = false; }
function clearError() { ui.error.hidden = true; ui.error.textContent = ''; }
function setStatus(message, error = false) {
  ui.status.textContent = message;
  ui.status.classList.toggle('error', error);
  ui.status.classList.toggle('pending', sending);
}
function updateCount() { ui.count.textContent = `${ui.message.value.length.toLocaleString('ko-KR')} / 2,000`; }
function updateControls() {
  const disabled = loading || sending || resetting || !config?.configured;
  ui.message.disabled = disabled;
  ui.send.disabled = disabled || !ui.message.value.trim();
  ui.voice.disabled = disabled;
  ui.reset.disabled = loading || sending || resetting;
  ui.refresh.disabled = loading || sending || resetting;
  ui.retryButton.disabled = disabled;
  for (const button of exampleButtons) button.disabled = disabled;
  ui.send.textContent = sending ? '답변 기다리는 중…' : '보내기 ↑';
  ui.history.setAttribute('aria-busy', String(sending || loading));
}
function scrollChat() { ui.history.scrollTop = ui.history.scrollHeight; }
function formattedTime(value) {
  if (!value || Number.isNaN(Date.parse(value))) return '';
  return new Intl.DateTimeFormat('ko-KR', {
    timeZone: 'Asia/Seoul', month: 'numeric', day: 'numeric', hour: 'numeric', minute: '2-digit',
  }).format(new Date(value));
}
function applyConfig(value) {
  config = value;
  const verified = value.configured && value.liveVerified;
  ui.provider.textContent = !value.configured ? '키 설정 필요'
    : verified ? '실제 응답 확인' : '키 설정됨 · 실연결 미확인';
  ui.provider.classList.toggle('configured', Boolean(value.configured && !verified));
  ui.provider.classList.toggle('verified', Boolean(verified));
  ui.model.textContent = value.model ? `Gemini · ${value.model}` : 'Gemini';
  const time = formattedTime(value.lastVerifiedAt);
  ui.verifiedAt.textContent = verified && time ? `최근 응답 확인 ${time} (한국 시간)` : '';
  ui.notice.textContent = value.notice || (value.configured
    ? '메시지를 보내 Gemini 응답을 확인해 보세요. 정책·법률 질문은 등록된 자료의 근거와 함께 안내해요.'
    : 'Gemini API 키를 설정한 뒤 실제 대화를 시작할 수 있어요.');
  ui.setup.hidden = Boolean(value.configured);
  updateControls();
}
async function api(path, options = {}, timeoutMs = 45000) {
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), timeoutMs);
  try {
    const response = await fetch(`/api/chatbot${path}`, {
      credentials: 'same-origin', ...options,
      headers: {Accept: 'application/json', ...(options.body ? {'Content-Type': 'application/json'} : {}), ...options.headers},
      signal: controller.signal,
    });
    if (response.status === 204) return null;
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
      throw {
        status: response.status, code: body.code || 'REQUEST_FAILED',
        message: typeof body.message === 'string' ? body.message : `요청을 처리하지 못했어요. (${response.status})`,
        retryable: body.retryable === true || response.status === 429 || response.status >= 500,
      };
    }
    return body;
  } catch (error) {
    if (typeof error?.status === 'number') throw error;
    throw {
      status: 0, code: controller.signal.aborted ? 'TIMEOUT' : 'NETWORK', retryable: true,
      message: controller.signal.aborted
        ? '답변을 기다리는 시간이 길어졌어요. 같은 요청 다시 보내기를 누르면 요청 번호를 유지해 확인해요.'
        : '서버에 연결하지 못했어요. VS Code의 실행 상태를 확인한 뒤 다시 시도해 주세요.',
    };
  } finally { window.clearTimeout(timer); }
}
function appendMessage(text, role, label) {
  const row = element('article', `message-row ${role === 'user' ? 'user' : 'assistant'}`);
  row.append(element('span', 'message-label', label || (role === 'user' ? '나' : '온이')),
    element('div', 'message-text', text));
  ui.history.append(row);
  scrollChat();
  return row;
}
function setDelivery(row, text) {
  let status = row.querySelector('.message-delivery');
  if (!status && text) { status = element('span', 'message-delivery'); row.append(status); }
  if (status) { status.textContent = text; status.hidden = !text; }
}
function appendWelcome() {
  appendMessage('안녕하세요, 온이에요. 오늘 어떤 마음이 드셨나요? 이야기를 나누거나, 궁금한 돌봄 지원을 함께 찾아볼 수 있어요.', 'assistant', '온이 · 시작 안내');
}
function safeSourceUrl(value) {
  try {
    const url = new URL(value);
    return url.protocol === 'https:' && !url.username && !url.password ? url.href : null;
  } catch { return null; }
}
function renderGrounding(rag) {
  if (!rag || rag.status === 'NOT_REQUESTED') return null;
  const descriptions = {
    SUPPORTED: ['등록 자료에서 근거 문장을 확인했어요', '아래 발췌문이 등록 자료에 실제로 있는지 대조했어요. 등록 자료는 요약본이며, 모든 정책·법률을 포함하지 않아요.'],
    NO_MATCH: ['등록 자료에서 관련 근거를 찾지 못했어요', '현재 자료로는 이 질문의 조건이나 금액을 확인할 수 없어요. 공식 기관에서 추가 확인이 필요해요.'],
    UNGROUNDED: ['답변에 사용할 근거를 확인하지 못했어요', '검색된 내용이 있어도 확인할 수 있는 근거 문장이 없으면 정책·법률 안내를 확정하지 않아요.'],
  };
  const description = descriptions[rag.status];
  if (!description) return null;
  const card = element('aside', `rag-status${rag.status === 'SUPPORTED' ? ' supported' : ''}`);
  card.append(element('strong', '', description[0]), element('p', '', description[1]));
  if (Number.isInteger(rag.retrievedChunks) && rag.retrievedChunks >= 0)
    card.append(element('small', '', `관련 자료 조각 ${rag.retrievedChunks}개 검색`));
  return card;
}
function renderResponse(response) {
  const retrievalOnly = response.provider === 'retrieval';
  const row = appendMessage(response.reply || '응답 내용을 확인하지 못했어요.', 'assistant',
    retrievalOnly ? '온이 · 자료 검색 결과' : '온이 · Gemini 응답');
  const grounding = renderGrounding(response.rag);
  if (grounding) row.append(grounding);
  if (Array.isArray(response.sources) && response.sources.length) {
    const list = element('div', 'source-list');
    for (const source of response.sources.slice(0, 8)) {
      const card = element('aside', 'source-card');
      const url = safeSourceUrl(source.sourceUrl);
      if (url) {
        const link = element('a', '', source.title || '공식 출처 확인');
        link.href = url; link.target = '_blank'; link.rel = 'noopener noreferrer'; link.referrerPolicy = 'no-referrer';
        card.append(link);
      } else card.append(element('strong', 'source-title', source.title || '등록 자료'));
      if (source.text) card.append(element('blockquote', '', source.text));
      if (source.reviewedAt) card.append(element('p', 'source-date', `자료 검토일 ${source.reviewedAt}`));
      list.append(card);
    }
    row.append(list);
  }
  row.append(element('span', 'response-meta', retrievalOnly
    ? '자료 검색으로 안내했어요. 이 응답에서는 Gemini를 호출하지 않았어요.'
    : `Gemini · ${response.model || config?.model || '서버 설정 모델'}`));
  if (response.liveVerified === true && config?.configured) applyConfig({...config, liveVerified: true});
  scrollChat();
}
function stopVoice() {
  voiceGeneration++;
  const active = recognition;
  recognition = null;
  ui.voice.textContent = '음성으로 입력';
  if (active) { try { active.abort(); } catch { /* already stopped */ } }
}
function discardRetry() {
  if (failed) setDelivery(failed.row, '전송되지 않음');
  failed = null;
  ui.retry.hidden = true;
}
async function refreshConfig(quiet = false) {
  try { applyConfig(await api('/config', {}, 10000)); }
  catch (error) {
    if (!quiet) {
      config = null;
      ui.provider.textContent = '서버 상태 확인 필요';
      ui.provider.classList.remove('verified', 'configured');
      ui.notice.textContent = 'VS Code에서 챗봇 서버가 실행 중인지 확인해 주세요.';
      showError(errorText(error));
      ui.setup.hidden = false;
    }
  }
}
async function sendChat(payload, retryRow = null) {
  if (sending || resetting || loading || !config?.configured) return;
  stopVoice(); ui.voiceConsent.hidden = true;
  sending = true; clearError(); ui.retry.hidden = true;
  const row = retryRow || appendMessage(payload.message, 'user');
  setDelivery(row, '답변 기다리는 중');
  updateControls(); setStatus('온이가 답변을 준비하고 있어요.');
  try {
    const response = await api('/chat', {method: 'POST', body: JSON.stringify(payload)});
    if (response.requestId !== payload.requestId || typeof response.reply !== 'string' || !response.reply.trim()
        || !['gemini', 'retrieval'].includes(response.provider)) {
      throw {status: 502, code: 'INVALID_RESPONSE', retryable: true,
        message: '응답 형식을 확인하지 못했어요. 같은 요청 번호로 다시 확인해 주세요.'};
    }
    setDelivery(row, '');
    renderResponse(response);
    failed = null; ui.message.value = ''; inputKind = 'TEXT'; ui.inputKind.textContent = '직접 입력'; updateCount();
    setStatus(response.provider === 'retrieval' ? '등록된 자료의 검색 결과를 안내했어요.' : 'Gemini 응답을 받았어요.');
    // A key being present is never enough to display a verified connection.
    await refreshConfig(true);
  } catch (error) {
    setDelivery(row, '전송 결과 확인 필요');
    failed = {payload, row};
    ui.retryMessage.textContent = errorText(error);
    ui.retry.hidden = error.retryable !== true;
    showError(errorText(error));
    setStatus('답변을 완료하지 못했어요.', true);
    if (error.status === 503) await refreshConfig(true);
  } finally {
    sending = false; updateControls(); ui.status.classList.remove('pending');
  }
}

ui.form.addEventListener('submit', (event) => {
  event.preventDefault();
  const message = ui.message.value.trim();
  if (!message || sending || !config?.configured) return;
  if (failed && failed.payload.message === message && failed.payload.inputKind === inputKind) {
    sendChat(failed.payload, failed.row);
  } else {
    discardRetry();
    sendChat({requestId: crypto.randomUUID(), message, inputKind});
  }
});
ui.message.addEventListener('input', () => {
  if (failed && ui.message.value.trim() !== failed.payload.message) discardRetry();
  updateCount(); updateControls();
});
ui.retryButton.addEventListener('click', () => { if (failed) sendChat(failed.payload, failed.row); });
byId('dismiss-retry').addEventListener('click', discardRetry);
exampleButtons.forEach((button) => button.addEventListener('click', () => {
  stopVoice(); discardRetry();
  ui.message.value = button.dataset.example; inputKind = 'TEXT'; ui.inputKind.textContent = '직접 입력';
  updateCount(); updateControls(); ui.message.focus();
}));
ui.refresh.addEventListener('click', async () => {
  if (sending || resetting || loading) return;
  loading = true; updateControls(); clearError();
  await refreshConfig();
  loading = false; updateControls();
});
ui.reset.addEventListener('click', async () => {
  if (sending || resetting || loading || !window.confirm('현재 브라우저의 대화를 지우고 새로 시작할까요?')) return;
  resetting = true; stopVoice(); ui.voiceConsent.hidden = true; updateControls(); clearError();
  try {
    await api('/conversation', {method: 'DELETE'}, 10000);
    failed = null; ui.retry.hidden = true; ui.message.value = ''; inputKind = 'TEXT';
    ui.inputKind.textContent = '직접 입력'; updateCount(); ui.history.replaceChildren(); appendWelcome();
    setStatus('새 대화를 시작했어요.');
  } catch (error) { showError(errorText(error)); }
  finally { resetting = false; updateControls(); }
});

ui.voice.addEventListener('click', () => {
  if (recognition) { stopVoice(); setStatus('음성인식을 멈췄어요. 문장을 확인하고 보내 주세요.'); return; }
  if (!SpeechRecognition) { setStatus('이 브라우저는 음성인식을 지원하지 않아요. 글로 입력해 주세요.', true); return; }
  ui.voiceConsent.hidden = false;
});
byId('cancel-voice').addEventListener('click', () => { ui.voiceConsent.hidden = true; });
byId('start-voice').addEventListener('click', () => {
  ui.voiceConsent.hidden = true;
  if (!SpeechRecognition || recognition || sending || loading || !config?.configured) return;
  const active = new SpeechRecognition();
  const generation = ++voiceGeneration;
  const base = ui.message.value.trim();
  recognition = active;
  active.lang = 'ko-KR'; active.interimResults = true; active.continuous = false;
  active.onstart = () => {
    if (generation !== voiceGeneration) return;
    ui.voice.textContent = '음성인식 멈추기';
    setStatus('듣고 있어요. 변환된 글을 확인한 뒤 직접 보내 주세요.');
  };
  active.onresult = (event) => {
    if (generation !== voiceGeneration || sending) return;
    const transcript = Array.from(event.results, (result) => result[0].transcript).join(' ');
    ui.message.value = `${base}${base ? '\n' : ''}${transcript}`.slice(0, 2000);
    inputKind = 'VOICE'; ui.inputKind.textContent = '음성에서 입력 · 수정 가능';
    discardRetry(); updateCount(); updateControls();
  };
  active.onerror = (event) => {
    if (generation !== voiceGeneration) return;
    const messages = {'not-allowed': '마이크 권한을 허용하지 않았어요.', 'audio-capture': '사용할 수 있는 마이크가 없어요.', network: '브라우저 음성인식 서비스에 연결하지 못했어요.', 'no-speech': '음성을 듣지 못했어요.'};
    setStatus(`${messages[event.error] || '음성인식을 완료하지 못했어요.'} 직접 입력할 수 있어요.`, true);
  };
  active.onend = () => {
    if (generation !== voiceGeneration) return;
    recognition = null; ui.voice.textContent = '음성으로 입력';
  };
  try { active.start(); }
  catch { recognition = null; setStatus('음성인식을 시작하지 못했어요. 직접 입력해 주세요.', true); }
});

async function initialize() {
  updateControls();
  const results = await Promise.allSettled([api('/config', {}, 10000), api('/conversation', {}, 10000)]);
  if (results[0].status === 'fulfilled') applyConfig(results[0].value);
  else {
    ui.provider.textContent = '서버 상태 확인 필요';
    ui.notice.textContent = 'VS Code에서 챗봇 서버가 실행 중인지 확인해 주세요.';
    ui.setup.hidden = false;
    showError(errorText(results[0].reason));
  }
  if (results[1].status === 'fulfilled' && Array.isArray(results[1].value?.messages)) {
    const messages = results[1].value.messages.slice(-80);
    for (const turn of messages) {
      if ((turn.role === 'user' || turn.role === 'assistant') && typeof turn.text === 'string')
        appendMessage(turn.text, turn.role, turn.role === 'user' ? '나' : '온이 · 이전 답변');
    }
    if (messages.length) setStatus('이 브라우저의 이전 대화를 불러왔어요.');
  } else if (results[1].status === 'rejected') showError(`이전 대화를 불러오지 못했어요. ${errorText(results[1].reason)}`);
  if (!ui.history.childElementCount) appendWelcome();
  if (!SpeechRecognition) byId('voice-help').textContent = '이 브라우저에서는 음성인식을 지원하지 않을 수 있어요. 글로 입력해 대화할 수 있어요.';
  loading = false; updateControls(); scrollChat();
}
initialize();
