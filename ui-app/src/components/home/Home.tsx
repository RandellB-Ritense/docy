import { useState, useEffect, FormEvent } from 'react';
import {
  Container,
  Paper,
  Typography,
  TextField,
  Button,
  Select,
  MenuItem,
  FormControl,
  InputLabel,
  Box,
  Alert,
  CircularProgress,
} from '@mui/material';
import {Project} from "../types.ts";

interface AskResponse {
  projectId: string;
  plan: string[];
  answer: string;
  verify: string[];
  meta: {
    retrieval: {
      hits: number;
      used: number;
      latencyMs: number;
    };
    traceId: string;
  };
}

function Home() {
    const [projects, setProjects] = useState<Project[]>([]);
    const [selectedProjectId, setSelectedProjectId] = useState<string>('');
  const [question, setQuestion] = useState('');
  const [loading, setLoading] = useState(true);
  const [asking, setAsking] = useState(false);
  const [response, setResponse] = useState<AskResponse | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    fetch('/api/projects')
      .then(res => res.json())
      .then((data: Project[]) => {
        setProjects(data || []);
        if (data.length > 0) {
          setSelectedProjectId(data[0].slug);
        }

        setLoading(false);
      })
      .catch(err => {
        console.error('Failed to load projects:', err);
        setLoading(false);
      });
  }, []);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!selectedProjectId || !question.trim()) return;

    setAsking(true);
    setError(null);
    setResponse(null);

    try {
      const res = await fetch('/api/ask', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          projectId: selectedProjectId,
          question: question,
          context: {
            implVersion: 'impl@dev',
            coreVersion: 'core@dev',
          },
          flags: {
            includePatches: true,
            includeVerifySteps: true,
          },
        }),
      });

      if (!res.ok) {
        throw new Error('Failed to get answer');
      }

      const data: AskResponse = await res.json();
      setResponse(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'An error occurred');
    } finally {
      setAsking(false);
    }
  };

  if (loading) {
    return (
      <Container maxWidth="md" sx={{ mt: 4, textAlign: 'center' }}>
        <CircularProgress />
      </Container>
    );
  }

  return (
    <Container maxWidth="md" sx={{ py: 4 }}>
      <Typography variant="h3" component="h1" gutterBottom>
        Implementation Engineer Docy
      </Typography>

      <Paper sx={{ p: 3, mb: 3 }}>
        <form onSubmit={handleSubmit}>
          <FormControl fullWidth sx={{ mb: 2 }}>
            <InputLabel>Project</InputLabel>
            <Select
              value={selectedProjectId}
              label="Project"
              onChange={(e) => setSelectedProjectId(e.target.value)}
            >
              {projects.map((project) => (
                <MenuItem key={project.id} value={project.slug}>
                  {project.name}
                </MenuItem>
              ))}
            </Select>
          </FormControl>

          <TextField
            fullWidth
            multiline
            rows={4}
            label="Question"
            placeholder="How do I extend feature X?"
            value={question}
            onChange={(e) => setQuestion(e.target.value)}
            sx={{ mb: 2 }}
          />

          <Button
            type="submit"
            variant="contained"
            disabled={!selectedProjectId || !question.trim() || asking}
          >
            {asking ? 'Asking...' : 'Ask'}
          </Button>
        </form>
      </Paper>

      {asking && (
        <Paper sx={{ p: 3, textAlign: 'center' }}>
          <CircularProgress />
          <Typography variant="body2" color="primary" sx={{ mt: 2 }}>
            Getting answer...
          </Typography>
        </Paper>
      )}

      {error && (
        <Paper sx={{ p: 3 }}>
          <Alert severity="error">Error: {error}</Alert>
        </Paper>
      )}

      {response && (
        <Paper sx={{ p: 3 }}>
          <Typography variant="body2" color="text.secondary" gutterBottom>
            <strong>Project:</strong> {selectedProjectId}
          </Typography>
          <Typography variant="body2" color="text.secondary" gutterBottom>
            <strong>Question:</strong> {question}
          </Typography>

          <Box sx={{ mt: 2, mb: 2 }}>
            <Typography variant="body2" color="text.secondary">
              Completed in {response.meta.retrieval.latencyMs}ms · Trace: {response.meta.traceId}
            </Typography>
          </Box>

          {response.plan.length > 0 && (
            <Box sx={{ mb: 3 }}>
              <Typography variant="h6" gutterBottom>
                Plan
              </Typography>
              <ul>
                {response.plan.map((item, idx) => (
                  <li key={idx}>{item}</li>
                ))}
              </ul>
            </Box>
          )}

          {response.answer && (
            <Box sx={{ mb: 3 }}>
              <Typography variant="h6" gutterBottom>
                Answer
              </Typography>
              <Paper
                component="pre"
                sx={{
                  p: 2,
                  bgcolor: '#f6f8fa',
                  overflow: 'auto',
                  fontFamily: 'monospace',
                }}
              >
                <code>{response.answer}</code>
              </Paper>
            </Box>
          )}

          {response.verify.length > 0 && (
            <Box sx={{ mb: 3 }}>
              <Typography variant="h6" gutterBottom>
                Verify
              </Typography>
              <ul>
                {response.verify.map((item, idx) => (
                  <li key={idx}>{item}</li>
                ))}
              </ul>
            </Box>
          )}
        </Paper>
      )}
    </Container>
  );
}

export default Home;
