const assistantForm = document.getElementById('assistant-form');
const assistantQuestion = document.getElementById('question');
const assistantMessages = document.getElementById('assistant-messages');
const assistantStatus = document.getElementById('assistant-status');
const askAssistant = document.getElementById('ask-assistant');
const topicButtons = assistantForm.querySelectorAll('button[data-question]');

// Fill the question box when a topic is selected.
for (const button of topicButtons) {
  button.addEventListener('click', () => {
    assistantQuestion.value = button.dataset.question;
    assistantQuestion.focus();
  });
}

// Tab can copy the example into an empty question box.
assistantQuestion.addEventListener('keydown', event => {
  if (event.key !== 'Tab' || event.shiftKey || event.ctrlKey || event.altKey || event.metaKey
      || assistantQuestion.readOnly || assistantQuestion.value.trim() || !assistantQuestion.placeholder) return;

  event.preventDefault();
  assistantQuestion.value = assistantQuestion.placeholder;
});

function addAssistantMessage(label, message, isQuestion = false) {
  const entry = document.createElement('div');
  entry.className = isQuestion ? 'assistant-message assistant-message--question' : 'assistant-message';

  const speaker = document.createElement('strong');
  speaker.textContent = label;
  const body = document.createElement('p');
  body.textContent = message;
  entry.append(speaker, body);
  assistantMessages.append(entry);
}

// Wait for a reply before letting the user send another question.
assistantForm.addEventListener('submit', async event => {
  event.preventDefault();
  const question = assistantQuestion.value.trim();
  if (!question || askAssistant.disabled) return;

  askAssistant.disabled = true;
  for (const button of topicButtons) button.disabled = true;
  assistantQuestion.readOnly = true;
  assistantStatus.textContent = 'Getting an answer…';

  try {
    const response = await api.post('/api/assistant/chat', { question }, {
      signal: AbortSignal.timeout(25_000),
    });
    const answer = response?.answer;
    if (typeof answer !== 'string' || !answer.trim()) throw new Error('Missing answer');
    addAssistantMessage('You', question, true);
    addAssistantMessage('Laundry Assistant', answer);
    assistantQuestion.value = '';
    assistantStatus.textContent = '';
  } catch (error) {
    assistantStatus.textContent = error instanceof ApiError && error.status === 503
      ? 'The laundry assistant is unavailable right now.'
      : 'Could not get an answer. Please try again.';
  } finally {
    askAssistant.disabled = false;
    for (const button of topicButtons) button.disabled = false;
    assistantQuestion.readOnly = false;
    assistantQuestion.focus();
  }
});
