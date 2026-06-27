import React, { useState, useEffect, useCallback } from 'react';
import Navbar from './Navbar.jsx';
import PendingSuggestions from './PendingSuggestions.jsx';
import AgentRoster from './AgentRoster.jsx';
import DispatchBoard from './DispatchBoard.jsx';
import {
  getOrders,
  getAllAgents,
  updateAgentStatus,
  updateSuggestionStatus,
  suggestReassignment,
  suggestReassignmentStream,
  getActiveStrategy,
  updateActiveStrategy
} from '../services/api.js';
import { AlertTriangle, CheckCircle } from 'lucide-react';

const Dashboard = () => {
  const [orders, setOrders] = useState([]);
  const [agents, setAgents] = useState([]);
  const [activeStrategy, setActiveStrategy] = useState('RULE_BASED');

  // Loading & Polling states
  const [isPolling, setIsPolling] = useState(false);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [loadingSuggestionId, setLoadingSuggestionId] = useState(null);
  const [loadingAgentId, setLoadingAgentId] = useState(null);
  const [loadingOrderId, setLoadingOrderId] = useState(null);

  // Streaming AI states
  const [activeStreamOrderId, setActiveStreamOrderId] = useState(null);
  const [streamTokens, setStreamTokens] = useState('');

  // Toast / Alert states
  const [alert, setAlert] = useState(null);

  const showAlert = (type, message) => {
    setAlert({ type, message });
    setTimeout(() => setAlert(null), 6000);
  };

  const fetchDashboardData = useCallback(async (isSilent = true) => {
    if (!isSilent) setIsRefreshing(true);
    try {
      const [ordersData, agentsData, strategyData] = await Promise.all([
        getOrders(),
        getAllAgents(),
        getActiveStrategy()
      ]);
      setOrders(ordersData);
      setAgents(agentsData);
      if (strategyData?.strategy) {
        setActiveStrategy(strategyData.strategy);
      }
    } catch (error) {
      console.error('Error fetching dashboard data:', error);
      if (!isSilent) showAlert('error', 'Failed to connect to ZipRun backend server. Please ensure Spring Boot is running on port 8080.');
    } finally {
      if (!isSilent) setIsRefreshing(false);
    }
  }, []);

  // Initial load & Polling setup
  useEffect(() => {
    fetchDashboardData(false);

    const pollInterval = setInterval(() => {
      setIsPolling(true);
      fetchDashboardData(true).finally(() => {
        setTimeout(() => setIsPolling(false), 800);
      });
    }, 5000); // 5 seconds polling

    return () => clearInterval(pollInterval);
  }, [fetchDashboardData]);

  // Handlers
  const handleToggleStrategy = async (strategy) => {
    try {
      const res = await updateActiveStrategy(strategy);
      setActiveStrategy(res.strategy);
      showAlert('success', `Successfully switched active routing strategy to ${res.strategy}`);
    } catch (error) {
      showAlert('error', 'Failed to update routing strategy.');
    }
  };

  const handleAgentStatusUpdate = async (agentId, status) => {
    setLoadingAgentId(agentId);
    try {
      await updateAgentStatus(agentId, status);
      showAlert('success', `Agent ${agentId} status updated to ${status}. ${status === 'OFFLINE' ? 'Agentic loop triggered asynchronously!' : ''}`);
      await fetchDashboardData(true);
    } catch (error) {
      const errorMsg = error.response?.data?.message || `Failed to update Agent ${agentId} status.`;
      showAlert('error', errorMsg);
    } finally {
      setLoadingAgentId(null);
    }
  };

  const handleAcceptSuggestion = async (suggestionId) => {
    setLoadingSuggestionId(suggestionId);
    try {
      await updateSuggestionStatus(suggestionId, 'ACCEPTED');
      showAlert('success', `Successfully accepted reassignment suggestion #${suggestionId}. Order reassigned.`);
      await fetchDashboardData(true);
    } catch (error) {
      const errorMsg = error.response?.data?.message || `Failed to accept suggestion #${suggestionId}.`;
      showAlert('error', errorMsg);
    } finally {
      setLoadingSuggestionId(null);
    }
  };

  const handleRejectSuggestion = async (suggestionId) => {
    setLoadingSuggestionId(suggestionId);
    try {
      await updateSuggestionStatus(suggestionId, 'REJECTED');
      showAlert('success', `Rejected suggestion #${suggestionId}. Order reverted to ASSIGNED status.`);
      await fetchDashboardData(true);
    } catch (error) {
      const errorMsg = error.response?.data?.message || `Failed to reject suggestion #${suggestionId}.`;
      showAlert('error', errorMsg);
    } finally {
      setLoadingSuggestionId(null);
    }
  };

  const handleSuggestReassignment = async (orderId) => {
    setLoadingOrderId(orderId);
    try {
      await suggestReassignment(orderId);
      showAlert('success', `Generated on-demand reassignment suggestion for Order ${orderId}`);
      await fetchDashboardData(true);
    } catch (error) {
      const errorMsg = error.response?.data?.message || `Failed to generate suggestion for Order ${orderId}.`;
      showAlert('error', `Failed to suggest: ${errorMsg}`);
    } finally {
      setLoadingOrderId(null);
    }
  };

  const handleSuggestStream = (orderId) => {
    setActiveStreamOrderId(orderId);
    setStreamTokens('');

    suggestReassignmentStream(
      orderId,
      (startMsg) => {
        setStreamTokens(startMsg);
      },
      (token) => {
        setStreamTokens(prev => prev + token);
      },
      (completedSuggestion) => {
        showAlert('success', `AI Streaming complete for Order ${orderId}. Suggestion queued.`);
        setActiveStreamOrderId(null);
        setStreamTokens('');
        fetchDashboardData(true);
      },
      (error) => {
        showAlert('error', `AI Stream Failed: ${error.message}`);
        setActiveStreamOrderId(null);
        setStreamTokens('');
        fetchDashboardData(true);
      }
    );
  };

  return (
    <div className="flex-1 flex flex-col bg-gray-900 text-gray-100 font-sans">
      <Navbar
        activeStrategy={activeStrategy}
        onToggleStrategy={handleToggleStrategy}
        onRefresh={() => fetchDashboardData(false)}
        isPolling={isPolling}
        isRefreshing={isRefreshing}
      />

      <main className="flex-1 p-6 space-y-8 max-w-7xl w-full mx-auto">
        {/* Alert Banner */}
        {alert && (
          <div className={`flex items-center space-x-3 p-4 rounded-xl border shadow-lg transition-all ${
            alert.type === 'success'
              ? 'bg-emerald-950/80 text-emerald-200 border-emerald-600'
              : 'bg-rose-950/80 text-rose-200 border-rose-600'
          }`}>
            {alert.type === 'success' ? <CheckCircle className="w-5 h-5 text-emerald-400 flex-shrink-0" /> : <AlertTriangle className="w-5 h-5 text-rose-400 flex-shrink-0" />}
            <span className="text-sm font-semibold">{alert.message}</span>
          </div>
        )}

        {/* Section 1: Pending Suggestions Queue */}
        <PendingSuggestions
          orders={orders}
          agents={agents}
          onAccept={handleAcceptSuggestion}
          onReject={handleRejectSuggestion}
          loadingId={loadingSuggestionId}
        />

        {/* Section 2: Active Fleet Roster & Load Visualisation */}
        <AgentRoster
          agents={agents}
          onStatusUpdate={handleAgentStatusUpdate}
          loadingAgentId={loadingAgentId}
        />

        {/* Section 3: Full Dispatch Board (Ceiling Feature) */}
        <DispatchBoard
          orders={orders}
          onSuggestReassignment={handleSuggestReassignment}
          onSuggestStream={handleSuggestStream}
          loadingOrderId={loadingOrderId}
          activeStreamOrderId={activeStreamOrderId}
          streamTokens={streamTokens}
        />
      </main>

      <footer className="bg-gray-800 border-t border-gray-700 py-4 px-6 text-center text-xs text-gray-400 mt-12">
        <p>ZipRun Operations AI Advisor — Built with Spring Boot 3.2 & React 18. Verified Agentic Re-planning Loop.</p>
      </footer>
    </div>
  );
};

export default Dashboard;
