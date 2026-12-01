/* ************************************************************************** */
/*                                                                            */
/*                                                        :::      ::::::::   */
/*   pipex_run_bonus.c                                  :+:      :+:    :+:   */
/*                                                    +:+ +:+         +:+     */
/*   By: jojo8356 <jojo8356@student.42.fr>          +#+  +:+       +#+        */
/*                                                +#+#+#+#+#+   +#+           */
/*   Created: 2026/11/08 12:00:00 by jojo8356          #+#    #+#             */
/*   Updated: 2026/11/08 12:00:00 by jojo8356         ###   ########.fr       */
/*                                                                            */
/* ************************************************************************** */

#include "pipex_bonus.h"

/*
** Bonus part.
**
** Multiple pipes:
**      ./pipex file1 cmd1 cmd2 cmd3 ... cmdn file2
** is `< file1 cmd1 | cmd2 | cmd3 | ... | cmdn > file2`.
**
** here_doc:
**      ./pipex here_doc LIMITER cmd1 cmd2 ... cmdn file
** is `cmd1 << LIMITER | cmd2 | ... | cmdn >> file`.
**
** Three decisions make or break this file:
**
**   1. The parent closes the write end of each pipe right after the fork that
**      created it. If it keeps one open, the reader never gets EOF and the
**      programme hangs: that is the pipex deadlock.
**   2. here_doc is read by the parent, before any fork. If the children read
**      stdin themselves they compete for the same lines and the body is split
**      randomly between them.
**   3. A failing `< infile` does not stop the chain (bash keeps going), but the
**      first command is skipped because its redirect failed. Every following
**      command must then read an empty stream, not inherit pipex's own stdin.
**      That is why the fallback is /dev/null and not "leave fd 0 alone".
*/

/*
** Returns the status of the last command: a shell pipeline without pipefail
** reports nothing else. pids[] is filled in command order.
*/
static int	px_reap(pid_t *pids, int n)
{
	int	i;
	int	status;
	int	ret;

	i = 0;
	ret = EXIT_USAGE;
	while (i < n)
	{
		if (waitpid(pids[i], &status, 0) < 0)
			return (free(pids), EXIT_USAGE);
		if (i == n - 1)
		{
			if (WIFEXITED(status))
				ret = WEXITSTATUS(status);
			else if (WIFSIGNALED(status))
				ret = 128 + WTERMSIG(status);
		}
		i++;
	}
	free(pids);
	return (ret);
}

static int	px_spawn_one(t_px *px, pid_t *pids, int i)
{
	int	pfd[2];

	pfd[0] = -1;
	pfd[1] = -1;
	if (i < px->ncmd - 1 && pipe(pfd) < 0)
		return (-1);
	pids[i] = fork();
	if (pids[i] < 0)
	{
		if (pfd[0] >= 0)
			close(pfd[0]);
		if (pfd[1] >= 0)
			close(pfd[1]);
		return (-1);
	}
	if (pids[i] == 0)
	{
		/* This forked child inherits the parent's heap-backed pid table.
		** Free its private copy before any early-exit path; Memcheck reports
		** inherited, still-reachable blocks when all leak kinds are errors.
		*/
		free(pids);
		px_child(px, pfd, i);
	}
	if (i < px->ncmd - 1)
		close(pfd[1]);
	if (px->prev >= 0 && px->prev != px->in_fd)
		close(px->prev);
	px->prev = pfd[0];
	return (0);
}

static int	px_spawn(t_px *px)
{
	pid_t	*pids;
	int		i;

	pids = malloc(sizeof(pid_t) * (size_t)px->ncmd);
	if (!pids)
		return (EXIT_USAGE);
	i = 0;
	while (i < px->ncmd)
	{
		if (px_spawn_one(px, pids, i) < 0)
			return (free(pids), EXIT_USAGE);
		i++;
	}
	return (px_reap(pids, px->ncmd));
}

/*
** Refuse an incomplete mandatory invocation before opening any path; in
** particular, do not accidentally create the would-be second command as an
** output file.
*/
static int	px_init(t_px *px, int ac, char **av, char **envp)
{
	memset(px, 0, sizeof(*px));
	px->envp = envp;
	px->in_fd = -1;
	if (ac < 5)
		return (px_usage(), -1);
	px->argv = av + 2;
	px->ncmd = ac - 3;
	px->out_file = av[ac - 1];
	if (!strcmp(av[1], "here_doc"))
	{
		px->argv++;
		px->ncmd--;
		px->in_fd = px_here_doc_file(av[2]);
		if (px->in_fd < 0)
			return (-1);
		px->append = 1;
	}
	px->prev = px->in_fd;
	if (px->prev < 0 && px_setup_in(px, av[1]) < 0)
		return (-1);
	return (0);
}

int	px_run_bonus(int ac, char **av, char **envp)
{
	t_px	px;

	if (px_init(&px, ac, av, envp) < 0)
		return (EXIT_USAGE);
	return (px_spawn(&px));
}
