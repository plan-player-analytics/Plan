// NodeJS library workaround where global is used instead of window.
import ActionButton from './components/input/button/ActionButton';
import React from 'react';
import { createRoot } from 'react-dom/client';
import './index.css';
import App from './App';

import '@fortawesome/fontawesome-free/css/all.min.css';

import { library } from '@fortawesome/fontawesome-svg-core';
import { fas } from '@fortawesome/free-solid-svg-icons';
import { far } from '@fortawesome/free-regular-svg-icons';
import { fab } from '@fortawesome/free-brands-svg-icons';

import { localeService } from './service/localeService';

(globalThis as any).global ||= globalThis;

library.add(fab);
library.add(fas);
library.add(far);

const container = document.getElementById('root')!;
const root = createRoot(container, {
    onUncaughtError: (error, errorInfo) => {
        console.error(error, errorInfo);
        // ... log error report
    },
    onCaughtError: (error, errorInfo) => {
        console.error(error, errorInfo);
        // ... log error report
    },
});
try {
    await localeService.init();
    root.render(
        <React.StrictMode>
            <App />
        </React.StrictMode>,
    );
} catch (error) {
    console.error('Failed to initialize locales', error);
    root.render(
        <main
            role='alert'
            style={{
                color: '#212529',
                lineHeight: 1.5,
                margin: '5rem auto',
                marginLeft: '14rem',
                maxWidth: '40rem',
                padding: '2rem',
            }}>
            <h1>Unable to load locale from backend</h1>
            <p>
                Try to reload the page. If this persists the issue could be that
            </p>
            <ul>
                <li>Plan webserver is offline</li>
                <li>
                    Routing in-front of Plan webserver is interfering in some
                    way.
                </li>
            </ul>
            <ActionButton onClick={() => window.location.reload()}>
                Reload page
            </ActionButton>
        </main>,
    );
}
