import React from 'react';
import { AlertCircle, CheckCircle, XCircle, UserCheck, Bot, Sparkles, Navigation, WifiOff, ShieldAlert } from 'lucide-react';

const PendingSuggestions = ({ orders, agents = [], onAccept, onReject, loadingId }) => {
  // Check for Total Fleet Outage (All Agents Offline)
  const isTotalOutage = agents.length > 0 && agents.every(a => a.status === 'OFFLINE');

  if (isTotalOutage) {
    return (
      <div className="bg-rose-950/30 rounded-2xl p-8 border border-rose-600 text-center shadow-lg flex flex-col items-center justify-center min-h-[220px]">
        <div className="bg-rose-900/50 p-4 rounded-full text-rose-300 mb-4 border border-rose-500/30 shadow">
          <AlertCircle className="w-8 h-8 text-rose-400 animate-pulse" />
        </div>
        <h3 className="text-xl font-bold text-rose-200 tracking-tight">No Online Agents Available</h3>
        <p className="text-sm text-rose-300/80 max-w-md mt-2 leading-relaxed">
          The entire delivery fleet is currently OFFLINE. There are no available agents to receive order reassignments. Please bring at least one agent online in the roster below to resume the agentic re-planning loop.
        </p>
      </div>
    );
  }

  const pendingOrders = orders.filter(o => o.status === 'REASSIGNMENT_PENDING');

  if (pendingOrders.length === 0) {
    return (
      <div className="bg-gray-800 rounded-2xl p-8 border border-gray-700 text-center shadow-md flex flex-col items-center justify-center min-h-[250px]">
        <div className="bg-gray-700/50 p-4 rounded-full text-gray-500 mb-3 border border-gray-600/30">
          <CheckCircle className="w-8 h-8 text-emerald-500" />
        </div>
        <h3 className="text-lg font-semibold text-gray-200">No Pending Reassignment Suggestions</h3>
        <p className="text-xs text-gray-400 max-w-sm mt-1">
          The fleet is operating smoothly. If an agent goes offline, the agentic loop will automatically detect affected orders and queue recommendations here.
        </p>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between px-1">
        <h2 className="text-lg font-bold text-white flex items-center gap-2">
          <AlertCircle className="w-5 h-5 text-amber-500" />
          Pending Reassignment Approvals
          <span className="bg-amber-500/10 text-amber-400 text-xs font-semibold px-2.5 py-0.5 rounded-full border border-amber-500/30">
            {pendingOrders.length} Action Required
          </span>
        </h2>
        <p className="text-xs text-gray-400">Review AI and Rule-based routing suggestions before committing</p>
      </div>

      <div className="grid grid-cols-1 gap-6">
        {pendingOrders.map(order => {
          const suggestion = order.currentSuggestion;
          const isAgenticLoop = suggestion?.triggerReason === 'AGENT_OFFLINE';
          const isLoading = loadingId === suggestion?.id;

          // Defensive UI Checks: Ensure recommended agent is online AND has spare capacity before allowing Accept
          const recommendedAgent = agents.find(a => a.id === suggestion?.recommendedAgentId);
          const isAgentOffline = recommendedAgent?.status === 'OFFLINE';
          const maxCap = recommendedAgent?.maxCapacity || 5;
          const isAtMaxCapacity = recommendedAgent && (recommendedAgent.activeOrderCount >= maxCap);

          return (
            <div
              key={order.id}
              className={`bg-gray-800 rounded-2xl border transition-all shadow-lg overflow-hidden ${
                isAgenticLoop ? 'border-purple-600/50 bg-gradient-to-r from-gray-800 via-gray-800 to-purple-950/20' : 'border-gray-700'
              }`}
            >
              {/* Card Header */}
              <div className="bg-gray-850 px-6 py-4 border-b border-gray-700 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 bg-gray-900/40">
                <div>
                  <div className="flex items-center gap-3">
                    <span className="text-sm font-bold text-white font-mono bg-gray-700 px-2.5 py-1 rounded border border-gray-600">
                      {order.id}
                    </span>
                    <span className="text-sm font-medium text-gray-200">{order.description}</span>
                  </div>
                  <div className="flex items-center gap-4 mt-2 text-xs text-gray-400">
                    <span>Current Assigned: <strong className="text-gray-300 font-mono">{order.assignedAgentId}</strong></span>
                    {order.zone && (
                      <span className="flex items-center gap-1">
                        <Navigation className="w-3 h-3 text-indigo-400" />
                        Zone: <strong className="text-gray-300">{order.zone}</strong>
                      </span>
                    )}
                    {order.weightClass && <span>Weight: <strong className="text-gray-300">{order.weightClass}</strong></span>}
                  </div>
                </div>

                {/* Visual Badge distinguishing Agentic Re-plans from Manually Requested */}
                <div className="flex items-center">
                  {isAgenticLoop ? (
                    <span className="flex items-center gap-1.5 bg-purple-900/60 text-purple-200 text-xs font-bold px-3 py-1.5 rounded-xl border border-purple-500 shadow-sm animate-pulse">
                      <Sparkles className="w-4 h-4 text-purple-300" />
                      AGENT_OFFLINE (Agentic Re-plan)
                    </span>
                  ) : (
                    <span className="flex items-center gap-1.5 bg-indigo-900/60 text-indigo-200 text-xs font-bold px-3 py-1.5 rounded-xl border border-indigo-500 shadow-sm">
                      <Bot className="w-4 h-4 text-indigo-300" />
                      INITIAL (Manual Request)
                    </span>
                  )}
                </div>
              </div>

              {/* Card Body: Suggestion Details */}
              {suggestion ? (
                <div className="p-6 flex flex-col md:flex-row items-start md:items-center justify-between gap-6">
                  <div className="flex-1 space-y-4">
                    <div className="flex items-center gap-4 flex-wrap">
                      <div className="bg-gray-900 px-4 py-3 rounded-xl border border-gray-700 flex items-center gap-3">
                        <div className={`p-2 rounded-lg border ${
                          isAgentOffline 
                            ? 'bg-rose-500/10 border-rose-500/20' 
                            : isAtMaxCapacity 
                            ? 'bg-amber-500/10 border-amber-500/20' 
                            : 'bg-emerald-500/10 border-emerald-500/20'
                        }`}>
                          {isAgentOffline ? <WifiOff className="w-5 h-5 text-rose-400" /> : isAtMaxCapacity ? <ShieldAlert className="w-5 h-5 text-amber-400" /> : <UserCheck className="w-5 h-5 text-emerald-400" />}
                        </div>
                        <div>
                          <p className="text-xs text-gray-400">Recommended Agent</p>
                          <p className={`text-sm font-bold font-mono ${
                            isAgentOffline 
                              ? 'text-rose-400 line-through' 
                              : isAtMaxCapacity 
                              ? 'text-amber-400' 
                              : 'text-white'
                          }`}>
                            {suggestion.recommendedAgentName} ({suggestion.recommendedAgentId})
                          </p>
                        </div>
                      </div>

                      {/* Confidence Score Bar */}
                      <div className="bg-gray-900 px-4 py-3 rounded-xl border border-gray-700 min-w-[180px]">
                        <div className="flex justify-between items-center mb-1">
                          <span className="text-xs text-gray-400 font-medium">Confidence Score</span>
                          <span className="text-xs font-bold text-emerald-400">
                            {Math.round(suggestion.confidenceScore * 100)}%
                          </span>
                        </div>
                        <div className="w-full bg-gray-700 h-2 rounded-full overflow-hidden">
                          <div
                            className="bg-emerald-500 h-2 rounded-full transition-all duration-500"
                            style={{ width: `${Math.min(100, Math.max(0, suggestion.confidenceScore * 100))}%` }}
                          ></div>
                        </div>
                      </div>
                    </div>

                    {/* AI Reasoning Verbatim */}
                    <div className="bg-gray-900/80 p-4 rounded-xl border border-gray-700/80">
                      <p className="text-xs font-bold text-gray-400 uppercase tracking-wider mb-1 flex items-center gap-1.5">
                        <Bot className="w-3.5 h-3.5 text-indigo-400" />
                        AI Advisor Reasoning (Verbatim)
                      </p>
                      <p className="text-sm text-gray-200 leading-relaxed font-sans italic">
                        "{suggestion.reasoning}"
                      </p>
                    </div>

                    {/* Offline Warning Banner if Recommended Agent is Offline */}
                    {isAgentOffline && (
                      <div className="flex items-center gap-2 bg-rose-950/60 text-rose-200 text-xs font-semibold p-2.5 rounded-lg border border-rose-600">
                        <WifiOff className="w-4 h-4 text-rose-400 flex-shrink-0 animate-bounce" />
                        <span>Recommended agent ({suggestion.recommendedAgentName}) is currently OFFLINE. Acceptance is automatically disabled. Please click Reject or bring the agent online.</span>
                      </div>
                    )}

                    {/* Max Capacity Warning Banner if Recommended Agent is at/above Max Capacity */}
                    {!isAgentOffline && isAtMaxCapacity && (
                      <div className="flex items-center gap-2 bg-amber-950/60 text-amber-200 text-xs font-semibold p-2.5 rounded-lg border border-amber-600">
                        <ShieldAlert className="w-4 h-4 text-amber-400 flex-shrink-0 animate-pulse" />
                        <span>Recommended agent ({suggestion.recommendedAgentName}) has reached maximum order limit capacity ({recommendedAgent.activeOrderCount} / {maxCap}). Acceptance is automatically disabled to prevent agent overload. Please click Reject or bring more agents online.</span>
                      </div>
                    )}
                  </div>

                  {/* Accept / Reject Action Buttons */}
                  <div className="flex md:flex-col items-center gap-3 w-full md:w-auto border-t md:border-t-0 md:border-l border-gray-700 pt-4 md:pt-0 md:pl-6">
                    <button
                      onClick={() => onAccept(suggestion.id)}
                      disabled={isLoading || isAgentOffline || isAtMaxCapacity}
                      className="flex-1 md:w-full flex items-center justify-center space-x-2 bg-emerald-600 hover:bg-emerald-500 text-white px-6 py-3 rounded-xl font-bold text-sm shadow-lg transition-all border border-emerald-500 disabled:opacity-50 disabled:cursor-not-allowed disabled:bg-gray-700 disabled:border-gray-600 hover:shadow-emerald-900/30"
                    >
                      <CheckCircle className="w-4 h-4" />
                      <span>Accept</span>
                    </button>
                    <button
                      onClick={() => onReject(suggestion.id)}
                      disabled={isLoading}
                      className="flex-1 md:w-full flex items-center justify-center space-x-2 bg-rose-600/80 hover:bg-rose-500 text-white px-6 py-3 rounded-xl font-bold text-sm shadow-md transition-all border border-rose-500/80 disabled:opacity-50"
                    >
                      <XCircle className="w-4 h-4" />
                      <span>Reject</span>
                    </button>
                  </div>
                </div>
              ) : (
                <div className="p-6 text-center text-sm text-gray-400 italic">
                  Loading suggestion details or AI reasoning...
                </div>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default PendingSuggestions;
