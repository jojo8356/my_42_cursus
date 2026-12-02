/* ************************************************************************** */
/* ** */
/* ** */
/*   simulation.c */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
#include "codexion.h"
#include "dongle.h"
#include "utils.h"
#include <stdlib.h>

static void	init_coders(t_sim *sim)
{
	int	i;

	sim->coders = malloc(sizeof(t_coder *) * (size_t)sim->n_coders);
	i = 0;
	while (i < sim->n_coders)
	{
		sim->coders[i] = malloc(sizeof(t_coder));
		sim->coders[i]->id = i + 1;
		sim->coders[i]->left = (i - 1 + sim->n_coders) % sim->n_coders;
		sim->coders[i]->right = i;
		sim->coders[i]->compile_count = 0;
		sim->coders[i]->last_compile_start = 0;
		sim->coders[i]->sim = sim;
		pthread_mutex_init(&sim->coders[i]->state_mutex, NULL);
		i++;
	}
}

static void	init_dongles(t_sim *sim)
{
	int	i;

	sim->dongles = malloc(sizeof(t_dongle *) * (size_t)sim->n_coders);
	i = 0;
	while (i < sim->n_coders)
	{
		sim->dongles[i] = malloc(sizeof(t_dongle));
		dongle_init(sim->dongles[i], 4);
		i++;
	}
}

void	init_sim(t_sim *sim)
{
	sim->stop = 0;
	sim->burned_out = 0;
	sim->waiter_seq = 0;
	sim->queue_epoch = 0;
	sim->waiters = NULL;
	sim->start_ms = now_ms();
	pthread_mutex_init(&sim->stop_mutex, NULL);
	pthread_cond_init(&sim->stop_cond, NULL);
	pthread_mutex_init(&sim->queue_mutex, NULL);
	pthread_cond_init(&sim->queue_cond, NULL);
	pthread_mutex_init(&sim->log_mutex, NULL);
	init_coders(sim);
	init_dongles(sim);
}

static void	cleanup_dongle(t_dongle *dongle)
{
	free(dongle->heap);
	pthread_mutex_destroy(&dongle->mutex);
	pthread_cond_destroy(&dongle->cond);
	free(dongle);
}

void	cleanup_sim(t_sim *sim)
{
	int	i;

	i = 0;
	while (i < sim->n_coders)
	{
		pthread_mutex_destroy(&sim->coders[i]->state_mutex);
		free(sim->coders[i]);
		cleanup_dongle(sim->dongles[i]);
		i++;
	}
	free(sim->coders);
	free(sim->dongles);
	pthread_mutex_destroy(&sim->log_mutex);
	pthread_mutex_destroy(&sim->queue_mutex);
	pthread_cond_destroy(&sim->queue_cond);
	pthread_mutex_destroy(&sim->stop_mutex);
	pthread_cond_destroy(&sim->stop_cond);
}
