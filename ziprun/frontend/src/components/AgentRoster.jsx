import React from 'react';
import { Users, Truck, Wifi, WifiOff, RefreshCw, Power } from 'lucide-react';

const AgentRoster = ({ agents, onStatusUpdate, loadingAgentId }) => {
  const getStatusBadge = (status) => {
    switch (status) {
      case 'AVAILABLE':
        return (
          <span className="flex items-center gap-1.5 bg-emerald-500/10 text-emerald-400 text-xs font-bold px-3 py-1 rounded-full border border-emerald-500/30">
            <Wifi className="w-3 h-3 text-emerald-400 animate-pulse" />
            AVAILABLE
          </span>
        );
      case 'BUSY':
        return (
          <span className="flex items-center gap-1.5 bg-amber-500/10 text-amber-400 text-xs font-bold px-3 py-1 rounded-full border border-amber-500/30">
            <Truck className="w-3 h-3 text-amber-400" />
            BUSY
          </span>
        );
      case 'OFFLINE':
        return (
          <span className="flex items-center gap-1.5 bg-rose-500/10 text-rose-400 text-xs font-bold px-3 py-1 rounded-full border border-rose-500/30">
            <WifiOff className="w-3 h-3 text-rose-400" />
            OFFLINE
          </span>
        );
      default:
        return <span className="bg-gray-700 text-gray-300 text-xs px-2.5 py-1 rounded-full">{status}</span>;
    }
  };

  return (
    <div className="bg-gray-800 rounded-2xl border border-gray-700 p-6 shadow-lg space-y-6">
      <div className="flex items-center justify-between border-b border-gray-700 pb-4">
        <div>
          <h2 className="text-lg font-bold text-white flex items-center gap-2">
            <Users className="w-5 h-5 text-indigo-400" />
            Active Fleet Roster & Load Visualisation
          </h2>
          <p className="text-xs text-gray-400 mt-0.5">Real-time status, active order loads vs max capacity, and zone affinity</p>
        </div>
        <div className="text-xs text-gray-400 bg-gray-900 px-3 py-1.5 rounded-lg border border-gray-700">
          Total Agents: <strong className="text-white">{agents.length}</strong>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-6">
        {agents.map(agent => {
          const maxCap = agent.maxCapacity || 5;
          const loadPercent = Math.min(100, Math.round((agent.activeOrderCount / maxCap) * 100));
          const isLoading = loadingAgentId === agent.id;

          return (
            <div key={agent.id} className="bg-gray-900 rounded-xl border border-gray-700/80 p-5 flex flex-col justify-between shadow-inner space-y-4 hover:border-gray-600 transition-colors">
              {/* Agent Top Bar */}
              <div className="flex items-center justify-between">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-bold text-white font-mono">{agent.id}</span>
                  </div>
                  <h3 className="text-base font-bold text-gray-100">{agent.name}</h3>
                  {agent.zone && (
                    <p className="text-xs text-indigo-300 font-medium mt-0.5">Zone: {agent.zone}</p>
                  )}
                </div>
                <div>{getStatusBadge(agent.status)}</div>
              </div>

              {/* Agent Load Visualisation */}
              <div className="space-y-1.5 bg-gray-800/60 p-3 rounded-lg border border-gray-700/50">
                <div className="flex justify-between items-center text-xs">
                  <span className="text-gray-400 font-medium">Active Order Load</span>
                  <span className="font-bold text-gray-200">
                    {agent.activeOrderCount} / {maxCap} Orders
                  </span>
                </div>
                <div className="w-full bg-gray-700 h-2 rounded-full overflow-hidden">
                  <div
                    className={`h-2 rounded-full transition-all duration-500 ${
                      loadPercent >= 100
                        ? 'bg-rose-500'
                        : loadPercent >= 60
                        ? 'bg-amber-500'
                        : 'bg-emerald-500'
                    }`}
                    style={{ width: `${loadPercent}%` }}
                  ></div>
                </div>
              </div>

              {/* Status Simulation Buttons (Triggers Agentic Loop) */}
              <div className="flex items-center gap-2 pt-2 border-t border-gray-800">
                {agent.status !== 'OFFLINE' ? (
                  <button
                    onClick={() => onStatusUpdate(agent.id, 'OFFLINE')}
                    disabled={isLoading}
                    className="flex-1 flex items-center justify-center space-x-1.5 bg-rose-600/20 hover:bg-rose-600/30 text-rose-300 border border-rose-500/30 py-2 px-3 rounded-lg text-xs font-semibold transition-all shadow-sm hover:text-white disabled:opacity-50"
                  >
                    <Power className="w-3.5 h-3.5 text-rose-400" />
                    <span>Simulate Offline (Agentic Loop)</span>
                  </button>
                ) : (
                  <button
                    onClick={() => onStatusUpdate(agent.id, 'AVAILABLE')}
                    disabled={isLoading}
                    className="flex-1 flex items-center justify-center space-x-1.5 bg-emerald-600/20 hover:bg-emerald-600/30 text-emerald-300 border border-emerald-500/30 py-2 px-3 rounded-lg text-xs font-semibold transition-all shadow-sm hover:text-white disabled:opacity-50"
                  >
                    <Wifi className="w-3.5 h-3.5 text-emerald-400" />
                    <span>Bring Agent Online</span>
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default AgentRoster;
