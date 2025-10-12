import {FormEvent, useEffect, useState} from 'react';
import {
    Alert,
    Box,
    Button,
    Container,
    List,
    ListItem,
    ListItemText,
    Paper,
    TextField,
    Typography,
} from '@mui/material';

type Project = { id: number; name: string; slug: string };


function AdminPanel() {
    const [projectName, setProjectName] = useState('');
    const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null);
    const [projects, setProjects] = useState<Project[]>([]);
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        (async () => {
            try {
                const res = await fetch('/api/projects');
                const data: Project[] = await res.json();
                setProjects(data || []);
                console.log('Projects:', data);
            } catch (e) {
                console.error('Failed to load projects:', e);
            }
        })();
    }, []);

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        if (!projectName.trim()) {
            setMessage({type: 'error', text: 'Project name cannot be empty'});
            return;
        }

        setLoading(true);
        setMessage(null);

        try {
            const response = await fetch('/api/admin/projects', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify({name: projectName.trim()}),
            });

            const data = await response.json();

            if (response.ok) {
                setMessage({type: 'success', text: `Project "${data.project}" added successfully!`});
                setProjects(data.projects || []);
                setProjectName('');
            } else {
                setMessage({type: 'error', text: data.error || 'Failed to add project'});
            }
        } catch (error) {
            setMessage({type: 'error', text: 'Network error. Please try again.'});
            console.error('Error adding project:', error);
        } finally {
            setLoading(false);
        }
    };

    async function handleDelete(project: Project) {
        await fetch(`/api/admin/projects/${project.id}`, {
            method: 'DELETE',
        });
        setProjects(projects.filter(p => p !== project));
    }

    return (
        <Container maxWidth="md" sx={{py: 4}}>
            <Typography variant="h3" component="h1" gutterBottom>
                Admin Panel
            </Typography>
            <Typography variant="body1" color="text.secondary" gutterBottom sx={{mb: 3}}>
                Add new projects to the system
            </Typography>

            <Paper sx={{p: 3, mb: 3}}>
                <form onSubmit={handleSubmit}>
                    <TextField
                        fullWidth
                        label="Project Name"
                        placeholder="e.g., customer-portal"
                        value={projectName}
                        onChange={(e) => setProjectName(e.target.value)}
                        sx={{mb: 2}}
                        disabled={loading}
                    />

                    <Button
                        type="submit"
                        variant="contained"
                        disabled={loading || !projectName.trim()}
                    >
                        {loading ? 'Adding...' : 'Add Project'}
                    </Button>
                </form>

                {message && (
                    <Box sx={{mt: 2}}>
                        <Alert severity={message.type}>{message.text}</Alert>
                    </Box>
                )}
            </Paper>

            {projects.length > 0 && (
                <Paper sx={{p: 3}}>
                    <Typography variant="h6" gutterBottom>
                        Current Projects
                    </Typography>
                    <List>
                        {projects.map((project) => (
                            <ListItem key={project.name}>
                                <ListItemText primary={project.name}/>
                                <Button
                                    type="button"
                                    variant="contained"
                                    onClick={() => handleDelete(project)}
                                    >
                                    Delete Project
                                </Button>
                            </ListItem>
                        ))}
                    </List>
                </Paper>
            )}
        </Container>
    );
}

export default AdminPanel;
