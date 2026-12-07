import './globals.css';

export const metadata = {
  title: 'Careflow | Doctor Portal',
  description:
    'A clear clinical workspace for appointments, patient records, consultations and diagnostic reports.',
  generator: 'v0.app',
  icons: {
    icon: [
      {
        url: '/icon-light-32x32.png',
        media: '(prefers-color-scheme: light)',
      },
      {
        url: '/icon-dark-32x32.png',
        media: '(prefers-color-scheme: dark)',
      },
      {
        url: '/icon.svg',
        type: 'image/svg+xml',
      },
    ],
    apple: '/apple-icon.png',
  },
};
export const viewport = {
  colorScheme: 'light',
  themeColor: '#e9eef1',
};
export default function RootLayout({ children }) {
  return (
    <html lang="en" className="bg-background">
      <body className="font-sans antialiased">
        {children}
      </body>
    </html>
  );
}
