import axios from 'axios';

// Using relative path '/api' so Vite proxy handles forwarding to http://localhost:8080/api.
// This entirely resolves CORS issues, localhost/127.0.0.1 mismatches, and Cloud IDE port forwarding rules.
const API_BASE_URL = '/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

export const getOrders = async (status = '') => {
  const response = await api.get(`/orders${status ? `?status=${status}` : ''}`);
  return response.data;
};

export const suggestReassignment = async (orderId) => {
  const response = await api.post(`/orders/${orderId}/suggest`);
  return response.data;
};

export const suggestReassignmentStream = (orderId, onStart, onToken, onComplete, onError) => {
  const eventSource = new EventSource(`${API_BASE_URL}/orders/${orderId}/suggest/stream`, {
    withCredentials: false
  });

  eventSource.addEventListener('START', (e) => {
    onStart(e.data);
  });

  eventSource.addEventListener('TOKEN', (e) => {
    onToken(e.data);
  });

  eventSource.addEventListener('COMPLETE', (e) => {
    const suggestion = JSON.parse(e.data);
    onComplete(suggestion);
    eventSource.close();
  });

  // Explicit custom ERROR event listener to instantly capture backend routing validation failures
  eventSource.addEventListener('ERROR', (e) => {
    onError(new Error(e.data));
    eventSource.close();
  });

  eventSource.onerror = (err) => {
    onError(new Error("AI Stream connection dropped or encountered a network timeout."));
    eventSource.close();
  };

  return eventSource;
};

export const getAllAgents = async () => {
  const response = await api.get('/agents');
  return response.data;
};

export const updateAgentStatus = async (agentId, status) => {
  const response = await api.patch(`/agents/${agentId}/status`, { status });
  return response.data;
};

export const updateSuggestionStatus = async (suggestionId, status) => {
  const response = await api.patch(`/suggestions/${suggestionId}`, { status });
  return response.data;
};

export const getActiveStrategy = async () => {
  const response = await api.get('/config/strategy');
  return response.data;
};

export const updateActiveStrategy = async (strategy) => {
  const response = await api.put('/config/strategy', { strategy });
  return response.data;
};
