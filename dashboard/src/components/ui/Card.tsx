'use client';

import { cn } from '@/lib/utils';
import { ReactNode } from 'react';

/**
 * Card Component
 *
 * Design pattern: Compound Component
 * - Consistent card styling across the app
 * - Variants for different use cases
 * - Composable with Card.Header, Card.Body, Card.Footer
 *
 * Usage:
 * ```
 * <Card variant="default">
 *   <Card.Header>Title</Card.Header>
 *   <Card.Body>Content</Card.Body>
 *   <Card.Footer>Actions</Card.Footer>
 * </Card>
 * ```
 */

interface CardProps {
  children: ReactNode;
  variant?: 'default' | 'interactive' | 'danger' | 'success';
  className?: string;
  onClick?: () => void;
}

function Card({ children, variant = 'default', className, onClick }: CardProps) {
  return (
    <div
      onClick={onClick}
      className={cn(
        // Base styles
        'rounded-xl border transition-all duration-200',
        // Variants
        {
          'bg-mag-surface/50 border-mag-border/60': variant === 'default',
          'bg-mag-surface/50 border-mag-border/60 hover:bg-mag-surface-raised/60 hover:border-mag-border-light/60 cursor-pointer':
            variant === 'interactive',
          'bg-mag-danger/10 border-mag-danger/30': variant === 'danger',
          'bg-emerald-500/10 border-emerald-500/30': variant === 'success',
        },
        className,
      )}
    >
      {children}
    </div>
  );
}

function CardHeader({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('px-4 py-3 border-b border-mag-border/60', className)}>{children}</div>;
}

function CardBody({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('px-4 py-3', className)}>{children}</div>;
}

function CardFooter({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('px-4 py-3 border-t border-mag-border/60', className)}>{children}</div>;
}

Card.Header = CardHeader;
Card.Body = CardBody;
Card.Footer = CardFooter;

export { Card };
