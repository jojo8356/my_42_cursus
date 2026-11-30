#ifndef PRINT_HPP
# define PRINT_HPP
# include <unistd.h>
# include <string.h>
# include <sys/wait.h>
# include <sstream>
# include <cerrno>
# include <fcntl.h>
# include <poll.h>
# include <signal.h>
# define B_SIZE 4096

extern "C"
{
	int ft_printf(const char *format, ...);
}
# define TEST(nb, test) {if (ac == 1 || testNumber == nb) test;}
# define SUBCATEGORY(min, max, output) {if (ac == 1 || (testNumber >= min && testNumber <= max)) output}

using namespace std;

extern int iTest;
extern int testNumber;
extern char * testName;
extern bool showTest;
extern bool testFailed;
int pipeOut, stdOut;

int createCompletionPipe(int pipefd[2])
{
	if (pipe(pipefd) < 0)
		return (-1);
	if (fcntl(pipefd[0], F_SETFD, FD_CLOEXEC) < 0
		|| fcntl(pipefd[1], F_SETFD, FD_CLOEXEC) < 0)
	{
		close(pipefd[0]);
		close(pipefd[1]);
		return (-1);
	}
	return (0);
}

/* The child closes this pipe when its stdout comparison and checks are done. */
int waitForChild(pid_t child, int completionFd)
{
	struct pollfd	completion;
	int				 timeoutMs;
	int				 pollResult;
	int				 status;

	timeoutMs = (TIMEOUT_US + 999) / 1000;
	if (timeoutMs < 1)
		timeoutMs = 1;
	completion.fd = completionFd;
	completion.events = POLLIN | POLLHUP;
	completion.revents = 0;
	do
		pollResult = poll(&completion, 1, timeoutMs);
	while (pollResult < 0 && errno == EINTR);
	close(completionFd);
	if (pollResult == 0)
	{
		kill(child, SIGKILL);
		while (waitpid(child, &status, 0) < 0 && errno == EINTR)
			;
		return (0);
	}
	if (pollResult < 0 || !(completion.revents & (POLLIN | POLLHUP)))
	{
		kill(child, SIGKILL);
		while (waitpid(child, &status, 0) < 0 && errno == EINTR)
			;
		return (-1);
	}
	while (waitpid(child, &status, 0) < 0)
	{
		if (errno != EINTR)
			return (-1);
	}
	if (!WIFEXITED(status) || WEXITSTATUS(status) != EXIT_SUCCESS)
		return (-1);
	return (1);
}

void printTestNumber(char * n, int limit)
{
	testNumber = atoi(n);
	cout << FG_LYELLOW << ", number: " << testNumber << RESET_ALL;
	if (testNumber == 0 || testNumber > limit)
		throw std::runtime_error("invalid test number");
	showTest = true;
}

void showTestInfos(void)
{
	cout << FG_MAGENTA << "args:      [";
	std::ostringstream cmd; cmd << "cat tests/" << testName << ".cpp | grep \"TEST(" << testNumber << ",\" | cut -d \"(\" -f 3 | rev | cut -c4- | rev | tr -d '\n'";
	system(cmd.str().c_str());
	cout << "]" << ENDL;
}

template<typename... Args>
void print(const char * s, Args... args)
{
	int		completionPipe[2];
	pid_t	actualTest;

	if (createCompletionPipe(completionPipe) < 0)
		throw std::runtime_error("completion pipe() failed");
	actualTest = fork(); stdOut = 1;
	setbuf(stdout, NULL);
	if (actualTest < 0)
	{
		close(completionPipe[0]);
		close(completionPipe[1]);
		throw std::runtime_error("I have dropped my fork");
	}
	else if (actualTest == 0)
	{
		close(completionPipe[0]);
		char	printfStr[B_SIZE], ft_printfStr[B_SIZE];
		int		printfRet, ft_printfRet;
		char	eof = EOF; 
		int		readReturn;
		int		p[2];

		if (pipe(p) < 0)
			throw std::runtime_error("pipe() failed");
		stdOut = dup(1); pipeOut = p[1]; dup2(pipeOut, 1);
	
		printfRet = printf(s, args...); write(1, &eof, 1);
		if ((readReturn = read(p[0], printfStr, B_SIZE)) < 0)
			throw std::runtime_error("read failed");
		printfStr[readReturn - 1] = 0;
		if (showTest)
		{
			dup2(stdOut, 1);
			showTestInfos();
			cout << FG_GREEN << "printf:    [" << printfStr << "] = " << printfRet << ENDL;
			dup2(pipeOut, 1);
		}
		ft_printfRet = ft_printf(s, args...); write(1, &eof, 1);
		if ((readReturn = read(p[0], ft_printfStr, B_SIZE)) < 0)
			throw std::runtime_error("read failed");
		ft_printfStr[readReturn - 1] = 0;
		close(p[0]); close(pipeOut); dup2(stdOut, 1);
		if (showTest)
			cout << FG_LGREEN << "ft_printf: [" << ft_printfStr << "] = " << ft_printfRet << ENDL;
		else
			check(!strcmp(ft_printfStr, printfStr) && printfRet == ft_printfRet);
		showLeaks();
		exit(testFailed ? EXIT_FAILURE : EXIT_SUCCESS);
	}
	else
	{
		int	waitResult;

		close(completionPipe[1]);
		waitResult = waitForChild(actualTest, completionPipe[0]);
		if (waitResult == 0)
		{
			if (showTest)
				cout << FG_BLUE << "ft_printf: " << FG_RED << "[TIMEOUT]" << ENDL;
			else
				cout << FG_RED << iTest << ".TIMEOUT ";
			exit(EXIT_FAILURE);
		}
		else if (waitResult < 0)
		{
			cerr << "Tripouille test child failed or was interrupted" << endl;
			exit(EXIT_FAILURE);
		}
		if (showTest)
			exit(EXIT_SUCCESS);
	}	
	++iTest;
}

template<typename requiredType=int, typename... Args>
void checkn(const char * s, Args... args)
{
	int		completionPipe[2];
	pid_t	actualTest;

	if (createCompletionPipe(completionPipe) < 0)
		throw std::runtime_error("completion pipe() failed");
	actualTest = fork(); stdOut = 1;
	setbuf(stdout, NULL);
	if (actualTest < 0)
	{
		close(completionPipe[0]);
		close(completionPipe[1]);
		throw std::runtime_error("I have dropped my fork");
	}
	else if (actualTest == 0)
	{
		close(completionPipe[0]);
		char	printfStr[B_SIZE], ft_printfStr[B_SIZE];
		int		printfRet, ft_printfRet;
		char	eof = EOF; 
		int		readReturn;
		int		p[2];
		unsigned long long int printfn = -1 , ft_printfn = -1;
	
		if (pipe(p) < 0)
			throw std::runtime_error("pipe() failed");
		stdOut = dup(1); pipeOut = p[1]; dup2(pipeOut, 1);
	
		printfRet = printf(s, args..., &printfn); write(1, &eof, 1);
		if ((readReturn = read(p[0], printfStr, B_SIZE)) < 0)
			throw std::runtime_error("read failed");
		printfStr[readReturn - 1] = 0;
		if (showTest)
		{
			dup2(stdOut, 1);
			showTestInfos();
			cout << FG_CYAN << "printf:    [" << printfStr << "] = " << printfRet << " n = " << (unsigned long long int)static_cast<requiredType>(printfn) << ENDL;
			dup2(pipeOut, 1);
		}
		
		ft_printfRet = ft_printf(s, args..., &ft_printfn); write(1, &eof, 1);
		if ((readReturn = read(p[0], ft_printfStr, B_SIZE)) < 0)
			throw std::runtime_error("read failed");
		ft_printfStr[readReturn - 1] = 0;
		close(p[0]); close(pipeOut); dup2(stdOut, 1);
		if (showTest)
		{
			cout << FG_BLUE << "ft_printf: [" << ft_printfStr << "] = " << ft_printfRet << " n = " << (unsigned long long int)static_cast<requiredType>(ft_printfn) << ENDL;
			if (printfn == ft_printfn) cout << FG_GREEN << "cast:      [OK]" << ENDL;
			else cout << FG_RED << "cast:      [KO]" << ENDL;
		}
		else
			check(!strcmp(ft_printfStr, printfStr) && printfRet == ft_printfRet && printfn == ft_printfn);
		showLeaks();
		exit(testFailed ? EXIT_FAILURE : EXIT_SUCCESS);
	}
	else
	{
		int	waitResult;

		close(completionPipe[1]);
		waitResult = waitForChild(actualTest, completionPipe[0]);
		if (waitResult == 0)
		{
			if (showTest)
				cout << FG_BLUE << "ft_printf: " << FG_RED << "[TIMEOUT]" << ENDL;
			else
				cout << FG_RED << iTest << ".TIMEOUT ";
			exit(EXIT_FAILURE);
		}
		else if (waitResult < 0)
		{
			cerr << "Tripouille test child failed or was interrupted" << endl;
			exit(EXIT_FAILURE);
		}
		if (showTest)
			exit(EXIT_SUCCESS);
	}	
	++iTest;
}

#endif