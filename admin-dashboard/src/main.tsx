// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import React from 'react';
import ReactDOM from 'react-dom/client';
import { App as AntApp, ConfigProvider } from 'antd';
import arEG from 'antd/locale/ar_EG';
import App from './App';
import { ErrorBoundary } from './components/ErrorBoundary';
import './styles.css';

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <ErrorBoundary>
      <ConfigProvider
        direction="rtl"
        locale={arEG}
        theme={{
          token: {
            colorPrimary: '#00875A',
            colorInfo: '#112B4A',
            colorWarning: '#D9A01C',
            colorBgLayout: '#F7F5F0',
            colorBgContainer: '#FFFFFF',
            colorBorderSecondary: '#E7E2D8',
            colorTextHeading: '#112B4A',
            borderRadius: 10,
            fontFamily: "'Cairo', system-ui, -apple-system, 'Segoe UI', sans-serif",
          },
        }}
      >
        <AntApp>
          <App />
        </AntApp>
      </ConfigProvider>
    </ErrorBoundary>
  </React.StrictMode>,
);
