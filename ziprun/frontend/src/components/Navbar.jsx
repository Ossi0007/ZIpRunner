import React from 'react';
import { RefreshCw, Zap, Cpu, ShieldCheck } from 'lucide-react';

const Navbar = ({ activeStrategy, onToggleStrategy, onRefresh, isPolling, isRefreshing }) => {
  return (
    <header className="bg-gray-800 border-b border-gray-700 px-6 py-4 flex flex-col md:flex-row items-center justify-between shadow-lg">
      <div className="flex items-center space-x-3 mb-4 md:mb-0">
        <div className="bg-indigo-600 p-2 rounded-lg text-white shadow-md flex items-center justify-center">
          <Zap className="w-6 h-6 animate-pulse" />
        </div>
        <div>
          <h1 className="text-xl font-bold text-white tracking-tight flex items-center gap-2">
            ZipRun <span className="text-xs font-semibold px-2.5 py-0.5 rounded bg-indigo-950 text-indigo-300 border border-indigo-700">Ops AI Advisor</span>
          </h1>
          <p className="text-xs text-gray-400">Reactive Reassignment Engine & Fleet Dispatch</p>
        </div>
      </div>

      <div className="flex items-center space-x-6">
        {/* Strategy Switcher */}
        <div className="flex items-center bg-gray-900 p-1.5 rounded-xl border border-gray-700 shadow-inner">
          <span className="text-xs font-medium text-gray-400 px-3">Routing Engine:</span>
          <button
            onClick={() => onToggleStrategy('RULE_BASED')}
            className={`flex items-center space-x-1 px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
              activeStrategy === 'RULE_BASED'
                ? 'bg-indigo-600 text-white shadow-md'
                : 'text-gray-400 hover:text-white'
            }`}
          >
            <ShieldCheck className="w-3.5 h-3.5 mr-1" />
            Rule-Based
          </button>
          <button
            onClick={() => onToggleStrategy('AI')}
            className={`flex items-center space-x-1 px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
              activeStrategy === 'AI'
                ? 'bg-purple-600 text-white shadow-md'
                : 'text-gray-400 hover:text-white'
            }`}
          >
            <Cpu className="w-3.5 h-3.5 mr-1" />
            AI Advisor
          </button>
        </div>

        {/* Refresh Controls */}
        <div className="flex items-center space-x-3">
          <div className="flex items-center space-x-2 bg-gray-900/50 px-3 py-1.5 rounded-lg border border-gray-700">
            <span className={`w-2 h-2 rounded-full ${isPolling ? 'bg-emerald-500 animate-ping' : 'bg-amber-500'}`}></span>
            <span className="text-xs text-gray-300 font-medium">Auto-Polling (5s)</span>
          </div>
          <button
            onClick={onRefresh}
            disabled={isRefreshing}
            className="flex items-center space-x-1.5 bg-gray-700 hover:bg-gray-600 active:bg-gray-800 text-white px-3.5 py-1.5 rounded-lg text-xs font-medium border border-gray-600 transition-colors shadow-sm disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isRefreshing ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </div>
      </div>
    </header>
  );
};

export default Navbar;
