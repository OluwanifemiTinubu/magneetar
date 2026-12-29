/**
 * @jest-environment jsdom
 */
import { describe, it, expect, jest, beforeEach } from '@jest/globals';
import { render, screen, act, fireEvent, within } from '@testing-library/react';
import '@testing-library/jest-dom/jest-globals';

// next/link requires a router context in tests — render a plain anchor instead.
jest.mock('next/link', () => {
  const Link = ({ href, children, ...props }: any) => (
    <a href={href} {...props}>
      {children}
    </a>
  );
  return Link;
});

import HomePage from '@/app/page';

async function renderPage() {
  await act(async () => {
    render(<HomePage />);
  });
}

describe('Landing Page', () => {
  beforeEach(() => {
    sessionStorage.clear();
  });

  it('renders every landing section', async () => {
    await renderPage();

    // Nav
    expect(screen.getAllByText('MAGNEETAR').length).toBeGreaterThan(0);

    // Hero
    expect(screen.getAllByText(/Protect/).length).toBeGreaterThan(0);
    expect(screen.getAllByText(/close/).length).toBeGreaterThan(0);
    expect(screen.getAllByText('Free software · AGPL-3.0 · No paid tiers').length).toBeGreaterThan(
      0,
    );

    // ProductShowcase (replaced VideoDemo)
    expect(screen.getByText('What you actually get.')).toBeInTheDocument();
    expect(screen.getByAltText('Command Center screenshot: Waari')).toBeInTheDocument();

    // ComparisonTable / Why Magneetar
    expect(screen.getByText('Not just another tracker.')).toBeInTheDocument();
    expect(screen.getAllByText('WHY MAGNEETAR').length).toBeGreaterThanOrEqual(1);

    // SocialProof
    expect(screen.getByText('Why people trust Magneetar.')).toBeInTheDocument();
    expect(screen.getAllByText('3s').length).toBeGreaterThanOrEqual(1);

    // Features grid — plain language, no jargon
    expect(screen.getAllByText('Theft Detection').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('One-Tap Remote Control').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('Photo & Audio Evidence').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('Police-Ready Reports').length).toBeGreaterThanOrEqual(1);

    // Built for Africa
    expect(screen.getByText('THE PROBLEM')).toBeInTheDocument();
    expect(screen.getByText('25M+')).toBeInTheDocument();
    expect(screen.getByText('11.7%')).toBeInTheDocument();
    expect(screen.getByText('Fewer than 1 in 8 thefts end in recovery')).toBeInTheDocument();
    expect(screen.getByText(/National Bureau of Statistics/)).toBeInTheDocument();

    // Download APK links
    const apkLinks = screen.getAllByRole('link', { name: /download apk/i });
    expect(apkLinks.length).toBeGreaterThan(0);
    apkLinks.forEach((link) => {
      expect(link).toHaveAttribute('href', '/download');
    });

    // No placeholder copy
    expect(
      screen.queryByText(/real adoption numbers coming as users arrive/i),
    ).not.toBeInTheDocument();

    // Security — plain language
    expect(screen.getByText('Your phone has its own lock')).toBeInTheDocument();
    expect(screen.getByText('Your password is protected')).toBeInTheDocument();
    expect(screen.getByText('Lost your login? Kill it instantly')).toBeInTheDocument();

    // Open source (replaced the old pricing section)
    expect(screen.getByText('OPEN SOURCE')).toBeInTheDocument();
    expect(screen.getByText('Free software.')).toBeInTheDocument();
    expect(screen.getAllByText('Free, forever').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('Runs on your hardware')).toBeInTheDocument();
    expect(screen.getByText('AGPL-3.0')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /source on github/i })).toHaveAttribute(
      'href',
      'https://github.com/OluwanifemiTinubu/magneetar',
    );
    expect(screen.queryByText('PRICING')).not.toBeInTheDocument();
    expect(screen.queryByText('₦500')).not.toBeInTheDocument();

    // CTA + Footer
    expect(screen.getByText('I have an account')).toBeInTheDocument();
    expect(screen.queryByText('API Docs (Swagger)')).not.toBeInTheDocument();
    expect(screen.queryByText('API Docs (ReDoc)')).not.toBeInTheDocument();
    expect(screen.getByText('System Status')).toBeInTheDocument();
    expect(screen.getAllByText('ALL SYSTEMS OPERATIONAL').length).toBeGreaterThan(0);
  });

  it('shows sign-in / signup CTAs when not authenticated', async () => {
    await renderPage();
    expect(screen.getAllByText('Sign in').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Get Started').length).toBeGreaterThan(0);
    expect(screen.queryByText('Launch Dashboard')).not.toBeInTheDocument();
  });

  it('shows launch-dashboard CTAs when a session exists', async () => {
    sessionStorage.setItem('mt_server_url', 'https://api.magneetar.me');
    sessionStorage.setItem('mt_api_key', 'some-key');
    await renderPage();
    expect((await screen.findAllByText('Launch Dashboard')).length).toBeGreaterThan(0);
    expect(screen.getAllByText('Open Command Center').length).toBeGreaterThan(0);
    expect(screen.queryByText('Get Started')).not.toBeInTheDocument();
  });

  it('toggles the mobile menu', async () => {
    await renderPage();
    const toggle = screen.getByRole('button', { name: 'Toggle menu' });
    expect(toggle).toHaveAttribute('aria-expanded', 'false');

    await act(async () => {
      fireEvent.click(toggle);
    });
    expect(toggle).toHaveAttribute('aria-expanded', 'true');

    await act(async () => {
      fireEvent.click(toggle);
    });
    expect(toggle).toHaveAttribute('aria-expanded', 'false');
  });

  it('shows only the chosen feature screenshot when a tab is picked', async () => {
    await renderPage();
    // The hero shows the Waari capture too, so look inside the showcase only.
    const showcase = within(screen.getByRole('region', { name: 'Product screenshots' }));
    expect(showcase.getByAltText('Command Center screenshot: Waari')).toBeInTheDocument();

    fireEvent.click(showcase.getByRole('button', { name: /^Commands/ }));
    expect(showcase.getByAltText('Command Center screenshot: Commands')).toBeInTheDocument();
    expect(showcase.queryByAltText('Command Center screenshot: Waari')).not.toBeInTheDocument();
  });
});
