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
import { useStreamAnswer } from '../../useStreamAnswer.ts';
import {Project} from "../types.ts";

function Home() {
    const [projects, setProjects] = useState<Project[]>([]);
    const [selectedProjectId, setSelectedProjectId] = useState<string>('');
  const [question, setQuestion] = useState('');
  const [loading, setLoading] = useState(true);
  const { streamState, startStream } = useStreamAnswer();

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

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (selectedProjectId && question.trim()) {
      startStream(selectedProjectId, question);
    }
  };

  const getStatusText = () => {
    switch (streamState.status) {
      case 'connecting':
        return 'Connecting to agent…';
      case 'streaming':
        return 'Streaming answer…';
      case 'done':
        return streamState.meta || 'Completed.';
      case 'error':
        return `Error: ${streamState.errorMessage}`;
      default:
        return '';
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
            disabled={!selectedProjectId || !question.trim() || streamState.status === 'streaming'}
          >
            Ask
          </Button>
        </form>
      </Paper>

      {streamState.status !== 'idle' && (
        <Paper sx={{ p: 3 }}>
          <Typography variant="body2" color="text.secondary" gutterBottom>
            <strong>Project:</strong> {streamState.projectId}
          </Typography>
          <Typography variant="body2" color="text.secondary" gutterBottom>
            <strong>Question:</strong> {streamState.question}
          </Typography>

          <Box sx={{ mt: 2, mb: 2 }}>
            {streamState.status === 'error' ? (
              <Alert severity="error">{getStatusText()}</Alert>
            ) : (
              <Typography
                variant="body2"
                color={streamState.status === 'done' ? 'text.secondary' : 'primary'}
              >
                {getStatusText()}
              </Typography>
            )}
          </Box>

          {streamState.plan.length > 0 && (
            <Box sx={{ mb: 3 }}>
              <Typography variant="h6" gutterBottom>
                Plan
              </Typography>
              <ul>
                {streamState.plan.map((item, idx) => (
                  <li key={idx}>{item}</li>
                ))}
              </ul>
            </Box>
          )}

          {streamState.answer && (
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
                <code>{streamState.answer}</code>
              </Paper>
            </Box>
          )}

          {streamState.verify.length > 0 && (
            <Box sx={{ mb: 3 }}>
              <Typography variant="h6" gutterBottom>
                Verify
              </Typography>
              <ul>
                {streamState.verify.map((item, idx) => (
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
