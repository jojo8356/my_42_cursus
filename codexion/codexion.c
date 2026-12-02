/* ************************************************************************** */
/* ** */
/* ** */
/*   codexion.c */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
#include "codexion.h"
#include "utils.h"
#include "coder.h"
#include "monitor.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static int	parse_field(const char *str, long min, long *out)
{
	long	val;

	if (parse_strict_int(str, &val) == 0)
		return (0);
	if (val < min)
		return (0);
	*out = val;
	return (1);
}

static int	parse_args(int argc, char **argv, t_sim *sim)
{
	long	val;

	if (argc != 9)
		return (0);
	if (parse_field(argv[1], 1, &val) == 0)
		return (0);
	sim->n_coders = (int)val;
	if (parse_field(argv[2], 1, &sim->tb) == 0)
		return (0);
	if (parse_field(argv[3], 0, &sim->tc) == 0)
		return (0);
	if (parse_field(argv[4], 0, &sim->td) == 0)
		return (0);
	if (parse_field(argv[5], 0, &sim->tr) == 0)
		return (0);
	if (parse_field(argv[6], 0, &sim->n_compiles) == 0)
		return (0);
	if (parse_field(argv[7], 0, &sim->cd) == 0)
		return (0);
	sim->edf = 0;
	if (strcmp(argv[8], "edf") == 0)
		sim->edf = 1;
	if (sim->edf == 0 && strcmp(argv[8], "fifo") != 0)
		return (0);
	return (1);
}

int	main(int argc, char **argv)
{
	t_sim		sim;
	pthread_t	*threads;
	int			i;

	if (parse_args(argc, argv, &sim) == 0)
		return (1);
	if (sim.n_compiles == 0)
		return (0);
	init_sim(&sim);
	threads = malloc(sizeof(pthread_t) * (size_t)(sim.n_coders + 1));
	i = 0;
	while (i < sim.n_coders)
	{
		pthread_create(&threads[i], NULL, coder_routine, sim.coders[i]);
		i++;
	}
	pthread_create(&threads[sim.n_coders], NULL, monitor_routine, &sim);
	while (i >= 0)
	{
		pthread_join(threads[i], NULL);
		i--;
	}
	free(threads);
	cleanup_sim(&sim);
	return (0);
}
