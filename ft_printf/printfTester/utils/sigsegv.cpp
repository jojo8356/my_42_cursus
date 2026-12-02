# include <unistd.h>
# include <stdlib.h>
# include "sigsegv.hpp"

extern int iTest;
extern bool showTest;
extern int stdOut;

static void writeNumber(int fd, int number)
{
	char digits[12];
	int count;

	count = 0;
	if (number <= 0)
		digits[count++] = '0';
	while (number > 0)
	{
		digits[count++] = '0' + number % 10;
		number /= 10;
	}
	while (count > 0)
		write(fd, &digits[--count], 1);
}

void sigsegv(int signal)
{
	static const char showMessage[] = "\033[34mft_printf: \033[93m[SIGSEGV]\033[0m\n";
	static const char yellow[] = "\033[93m";
	static const char failed[] = ".SIGSEGV ";

	(void)signal;
	dup2(stdOut, STDOUT_FILENO);
	if (showTest)
		write(STDOUT_FILENO, showMessage, sizeof(showMessage) - 1);
	else
	{
		write(STDOUT_FILENO, yellow, sizeof(yellow) - 1);
		writeNumber(STDOUT_FILENO, iTest);
		write(STDOUT_FILENO, failed, sizeof(failed) - 1);
	}
	_exit(EXIT_FAILURE);
}
