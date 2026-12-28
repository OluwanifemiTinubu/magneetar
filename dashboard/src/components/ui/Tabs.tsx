'use client';

import { cn } from '@/lib/utils';
import { TabId } from '@/types';
import { LucideIcon } from 'lucide-react';

interface Tab {
  id: TabId;
  label: string;
  icon?: LucideIcon;
  badge?: number;
}

interface TabsProps {
  tabs: Tab[];
  activeTab: TabId;
  onTabChange: (tab: TabId) => void;
}

export function Tabs({ tabs, activeTab, onTabChange }: TabsProps) {
  return (
    <div className="px-2 pt-2 pb-0 border-b border-mag-border bg-mag-surface shrink-0">
      <div className="flex gap-1 overflow-x-auto scrollbar-hide pb-2">
        {tabs.map((tab) => {
          const Icon = tab.icon;
          const isActive = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              onClick={() => onTabChange(tab.id)}
              title={tab.label}
              className={cn(
                'flex items-center gap-1.5 px-3 py-2 rounded-lg whitespace-nowrap',
                'text-[11px] font-bold font-mono uppercase tracking-wider',
                'cursor-pointer transition-all duration-200',
                'active:scale-[0.97] shrink-0',
                isActive
                  ? 'bg-mag-primary/[0.08] text-mag-primary border border-mag-primary/30'
                  : 'text-mag-text-muted hover:text-mag-text hover:bg-surface-hover bg-transparent border border-transparent',
              )}
            >
              {Icon && (
                <Icon size={12} className={isActive ? 'text-mag-primary' : 'text-mag-text-muted'} />
              )}
              <span>{tab.label}</span>
              {tab.badge !== undefined && tab.badge > 0 && (
                <span className="px-1 py-0.5 text-[11px] font-bold bg-red-500/90 text-white rounded-full leading-none">
                  {tab.badge}
                </span>
              )}
            </button>
          );
        })}
      </div>
    </div>
  );
}
