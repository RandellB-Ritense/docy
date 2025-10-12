import { useState, useEffect, useCallback } from 'react';
import { StreamState, StreamEventData } from './types.ts';

export function useStreamAnswer() {
  const [streamState, setStreamState] = useState<StreamState>({
    status: 'idle',
    projectId: '',
    question: '',
    traceId: '',
    plan: [],
    answer: '',
    verify: [],
    meta: '',
  });

  const startStream = useCallback((projectId: string, question: string) => {
    const traceId = crypto.randomUUID();
    
    setStreamState({
      status: 'connecting',
      projectId,
      question,
      traceId,
      plan: [],
      answer: '',
      verify: [],
      meta: '',
    });

    const url = `/api/ask/stream?projectId=${encodeURIComponent(projectId)}&question=${encodeURIComponent(question)}&traceId=${traceId}`;
    const eventSource = new EventSource(url);

    eventSource.addEventListener('start', (event) => {
      const data: StreamEventData = JSON.parse(event.data);
      setStreamState(prev => ({
        ...prev,
        status: 'streaming',
        plan: data.plan || [],
        verify: data.verify || [],
      }));
    });

    eventSource.addEventListener('token', (event) => {
      const data: StreamEventData = JSON.parse(event.data);
      if (data.content) {
        setStreamState(prev => ({
          ...prev,
          answer: prev.answer + data.content,
        }));
      }
    });

    eventSource.addEventListener('done', (event) => {
      const data: StreamEventData = JSON.parse(event.data);
      const metaParts: string[] = [];
      
      if (data.latencyMs !== undefined) {
        metaParts.push(`Latency: ${data.latencyMs} ms`);
      }
      if (data.traceId) {
        metaParts.push(`Trace: ${data.traceId}`);
      }

      setStreamState(prev => ({
        ...prev,
        status: 'done',
        verify: data.verify || prev.verify,
        meta: metaParts.join(' · '),
      }));
      eventSource.close();
    });

    eventSource.addEventListener('error', (event) => {
      const data: StreamEventData = JSON.parse(event.data);
      setStreamState(prev => ({
        ...prev,
        status: 'error',
        errorMessage: data.message || 'Unexpected error during streaming',
      }));
      eventSource.close();
    });

    eventSource.onerror = () => {
      setStreamState(prev => ({
        ...prev,
        status: 'error',
        errorMessage: 'Connection lost',
      }));
      eventSource.close();
    };

    return () => {
      eventSource.close();
    };
  }, []);

  return { streamState, startStream };
}
