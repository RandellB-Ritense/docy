export interface StreamEventData {
  traceId?: string;
  projectId?: string;
  plan?: string[];
  verify?: string[];
  content?: string;
  latencyMs?: number;
  meta?: {
    retrieval?: {
      hits: number;
      used: number;
      latencyMs: number;
    };
    models?: {
      gen: string;
      embed: string;
    } | null;
    versions?: {
      impl?: string;
      core?: string;
    };
    traceId?: string;
  };
  message?: string;
  implVersion?: string;
  coreVersion?: string;
}

export interface StreamState {
  status: 'idle' | 'connecting' | 'streaming' | 'done' | 'error';
  projectId: string;
  question: string;
  traceId: string;
  plan: string[];
  answer: string;
  verify: string[];
  meta: string;
  errorMessage?: string;
}
