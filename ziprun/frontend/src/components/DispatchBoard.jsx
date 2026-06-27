import React, { useState, useEffect } from 'react';
import { Package, Clock, Bot, Play, CheckCircle2, RotateCw } from 'lucide-react';

const DispatchBoard = ({ orders, onSuggestReassignment, onSuggestStream, loadingOrderId, activeStreamOrderId, streamTokens }) => {
  const [filter, setFilter] = useState('ALL');
  const [now, setNow] = useState(new Date());

  useEffect(() => {
    const interval = setInterval(() => setNow(new Date()), 10000);
    return () => clearInterval(interval);
  }, []);

  const filteredOrders = filter === 'ALL' ? orders : orders.filter(o => o.status === filter);

  // Helper to compute SLA status and remaining minutes
  const getSlaDisplay = (deadlineStr, status) => {
    if (status === 'DELIVERED') {
      return { text: 'Delivered On Time', color: 'text-gray-400 bg-gray-800 border-gray-700', isCritical: false };
    }
    if (!deadlineStr) {
      return { text: '2 hrs remaining', color: 'text-emerald-400 bg-emerald-500/10 border-emerald-500/30', isCritical: false };
    }

    const deadline = new Date(deadlineStr);
    const diffMs = deadline - now;
    const diffMins = Math.round(diffMs / 60000);

    if (diffMins < 0) {
      return { text: `SLA Breached (${Math.abs(diffMins)}m overdue)`, color: 'text-rose-400 bg-rose-500/10 border-rose-500/30 animate-pulse', isCritical: true };
    } else if (diffMins <= 45) {
      return { text: `SLA Warning (${diffMins}m left)`, color: 'text-amber-400 bg-amber-500/10 border-amber-500/30', isCritical: true };
    } else {
      return { text: `SLA Healthy (${diffMins}m left)`, color: 'text-emerald-400 bg-emerald-500/10 border-emerald-500/30', isCritical: false };
    }
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case 'ASSIGNED':
        return <span className="bg-blue-500/10 text-blue-400 text-xs font-bold px-2.5 py-1 rounded-md border border-blue-500/30">ASSIGNED</span>;
      case 'REASSIGNMENT_PENDING':
        return <span className="bg-amber-500/10 text-amber-400 text-xs font-bold px-2.5 py-1 rounded-md border border-amber-500/30">REASSIGNMENT_PENDING</span>;
      case 'REASSIGNED':
        return <span className="bg-purple-500/10 text-purple-400 text-xs font-bold px-2.5 py-1 rounded-md border border-purple-500/30">REASSIGNED</span>;
      case 'DELIVERED':
        return <span className="bg-emerald-500/10 text-emerald-400 text-xs font-bold px-2.5 py-1 rounded-md border border-emerald-500/30">DELIVERED</span>;
      default:
        return <span className="bg-gray-700 text-gray-300 text-xs px-2.5 py-1 rounded-md">{status}</span>;
    }
  };

  return (
    <div className="bg-gray-800 rounded-2xl border border-gray-700 p-6 shadow-lg space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 border-b border-gray-700 pb-4">
        <div>
          <h2 className="text-lg font-bold text-white flex items-center gap-2">
            <Package className="w-5 h-5 text-emerald-400" />
            Full Dispatch Board & SLA Tracking
          </h2>
          <p className="text-xs text-gray-400 mt-0.5">Live order statuses, SLA countdowns, zone tracking, and on-demand AI routing triggers</p>
        </div>

        {/* Status Filter Tabs */}
        <div className="flex items-center gap-1 bg-gray-900 p-1.5 rounded-xl border border-gray-700 overflow-x-auto">
          {['ALL', 'ASSIGNED', 'REASSIGNMENT_PENDING', 'REASSIGNED', 'DELIVERED'].map(tab => (
            <button
              key={tab}
              onClick={() => setFilter(tab)}
              className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all whitespace-nowrap ${
                filter === tab
                  ? 'bg-gray-700 text-white shadow'
                  : 'text-gray-400 hover:text-white'
              }`}
            >
              {tab}
            </button>
          ))}
        </div>
      </div>

      {/* Orders Table / List */}
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-gray-700 text-xs font-bold text-gray-400 uppercase tracking-wider bg-gray-900/50">
              <th className="py-3.5 px-4 rounded-l-xl">Order ID & Details</th>
              <th className="py-3.5 px-4">Assigned Agent</th>
              <th className="py-3.5 px-4">Zone & Weight</th>
              <th className="py-3.5 px-4">SLA Countdown</th>
              <th className="py-3.5 px-4">Status</th>
              <th className="py-3.5 px-4 text-right rounded-r-xl">Routing Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-700/60 text-sm">
            {filteredOrders.length === 0 ? (
              <tr>
                <td colSpan="6" className="py-8 text-center text-gray-400 text-xs italic">
                  No orders found matching status '{filter}'
                </td>
              </tr>
            ) : (
              filteredOrders.map(order => {
                const sla = getSlaDisplay(order.slaDeadline, order.status);
                const isStreaming = activeStreamOrderId === order.id;
                const isLoading = loadingOrderId === order.id;

                return (
                  <React.Fragment key={order.id}>
                    <tr className="hover:bg-gray-750 transition-colors group">
                      <td className="py-4 px-4">
                        <div className="font-bold text-white font-mono">{order.id}</div>
                        <div className="text-xs text-gray-300 font-medium mt-0.5">{order.description}</div>
                      </td>
                      <td className="py-4 px-4 font-mono font-bold text-indigo-300">
                        {order.assignedAgentId}
                      </td>
                      <td className="py-4 px-4 text-xs">
                        <div className="text-gray-200 font-semibold">{order.zone || 'Unassigned Zone'}</div>
                        <div className="text-gray-400 mt-0.5">Weight: {order.weightClass || 'MEDIUM'}</div>
                      </td>
                      <td className="py-4 px-4">
                        <span className={`flex items-center gap-1.5 text-xs font-bold px-3 py-1 rounded-full border w-max ${sla.color}`}>
                          <Clock className="w-3.5 h-3.5" />
                          {sla.text}
                        </span>
                      </td>
                      <td className="py-4 px-4">
                        {getStatusBadge(order.status)}
                      </td>
                      <td className="py-4 px-4 text-right">
                        <div className="flex items-center justify-end gap-2">
                          {order.status === 'ASSIGNED' && (
                            <>
                              <button
                                onClick={() => onSuggestReassignment(order.id)}
                                disabled={isLoading || isStreaming}
                                className="flex items-center space-x-1 bg-indigo-600 hover:bg-indigo-500 text-white px-3 py-1.5 rounded-lg text-xs font-bold shadow transition-all border border-indigo-500 disabled:opacity-50"
                                title="On-demand instant suggestion"
                              >
                                <Bot className="w-3.5 h-3.5" />
                                <span>Suggest</span>
                              </button>
                              <button
                                onClick={() => onSuggestStream(order.id)}
                                disabled={isLoading || isStreaming}
                                className="flex items-center space-x-1 bg-purple-600 hover:bg-purple-500 text-white px-3 py-1.5 rounded-lg text-xs font-bold shadow transition-all border border-purple-500 disabled:opacity-50"
                                title="Stream AI Reasoning Token by Token via SSE"
                              >
                                <Play className="w-3.5 h-3.5" />
                                <span>Stream AI</span>
                              </button>
                            </>
                          )}
                          {order.status === 'REASSIGNMENT_PENDING' && (
                            <span className="text-xs text-amber-400 font-semibold italic flex items-center gap-1 justify-end">
                              <RotateCw className="w-3.5 h-3.5 animate-spin" />
                              Approval Pending
                            </span>
                          )}
                          {order.status === 'REASSIGNED' && (
                            <span className="text-xs text-purple-400 font-semibold flex items-center gap-1 justify-end">
                              <CheckCircle2 className="w-3.5 h-3.5 text-purple-400" />
                              Reassigned
                            </span>
                          )}
                        </div>
                      </td>
                    </tr>

                    {/* Stream Tokens Visualization Row */}
                    {isStreaming && (
                      <tr className="bg-gray-900/80">
                        <td colSpan="6" className="py-3 px-6 border-l-4 border-purple-500">
                          <div className="space-y-1">
                            <p className="text-xs font-bold text-purple-400 uppercase tracking-wider flex items-center gap-1.5">
                              <Bot className="w-3.5 h-3.5 animate-bounce" />
                              AI Advisor Thinking in Real Time (SSE Streaming)...
                            </p>
                            <p className="text-sm text-gray-200 font-sans italic pl-2 border-l border-gray-700 min-h-[24px]">
                              {streamTokens || 'Connecting to AI Gateway...'}
                            </p>
                          </div>
                        </td>
                      </tr>
                    )}
                  </React.Fragment>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};

export default DispatchBoard;
