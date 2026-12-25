// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import React from 'react';
import { Button, Result } from 'antd';

interface ErrorBoundaryState {
  hasError: boolean;
}

export class ErrorBoundary extends React.Component<React.PropsWithChildren, ErrorBoundaryState> {
  state: ErrorBoundaryState = { hasError: false };

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { hasError: true };
  }

  componentDidCatch(error: Error): void {
    console.error('[SANAD][Dashboard] Uncaught UI error:', error.message);
  }

  render() {
    if (this.state.hasError) {
      return (
        <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', background: '#F7F5F0' }}>
          <Result
            status="error"
            title="حدث خطأ غير متوقع في واجهة الإدارة"
            subTitle="تم حفظ استقرار النظام. يمكنك إعادة تحميل الصفحة للمتابعة."
            extra={
              <Button type="primary" onClick={() => window.location.reload()}>
                إعادة تحميل الصفحة
              </Button>
            }
          />
        </div>
      );
    }
    return this.props.children;
  }
}
